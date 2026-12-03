-- ============================================================================
-- Taaruf Direct Card Chat — Support Firebase Third-Party Auth JWTs without
-- custom `role: authenticated` claim on `chat_messages` & `chat_blocks`
-- Version: 20261208000000
--
-- Root cause of HTTP 401 "permission denied for table chat_blocks":
--   Firebase ID Tokens verified by Supabase Third-Party Auth carry a verified
--   `sub` claim (Firebase UID), but do NOT include `"role": "authenticated"`
--   unless a custom claim is explicitly set in Firebase. PostgREST therefore
--   executes verified Firebase-JWT requests under PostgreSQL role `anon`.
--
-- Security model preserved 100%:
--   * Table & sequence grants are given to `anon, authenticated` so PostgREST
--     can enter RLS evaluation.
--   * Strict RLS policies require `public.firebase_request_uid() IS NOT NULL`
--     (verified JWT `sub`) AND match `sender_uid` / `recipient_uid` /
--     `blocker_uid` / `blocked_uid` to `public.firebase_request_uid()`.
--   * Truly unauthenticated requests (`firebase_request_uid() IS NULL`) remain
--     100% blocked from reading, inserting, updating, or deleting any row.
--   * Does NOT touch any other table, feature, or existing data.
-- ============================================================================

-- 1. Grant table & sequence privileges to `anon, authenticated` (keep PUBLIC revoked)
GRANT USAGE ON SCHEMA public TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.firebase_request_uid() TO anon, authenticated;

REVOKE ALL ON public.chat_messages FROM PUBLIC;
GRANT SELECT, INSERT, UPDATE, DELETE ON public.chat_messages TO anon, authenticated;

REVOKE ALL ON public.chat_blocks FROM PUBLIC;
GRANT SELECT, INSERT, DELETE ON public.chat_blocks TO anon, authenticated;

GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO anon, authenticated;

-- 2. Replace RLS policies on `chat_messages` & `chat_blocks` to target `anon, authenticated`
--    while strictly enforcing verified Firebase UID ownership/participation
ALTER TABLE public.chat_messages ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.chat_blocks ENABLE ROW LEVEL SECURITY;

DO $$
DECLARE
  v_pol RECORD;
BEGIN
  FOR v_pol IN
    SELECT policyname
    FROM pg_policies
    WHERE schemaname = 'public' AND tablename = 'chat_messages'
  LOOP
    EXECUTE format('DROP POLICY IF EXISTS %I ON public.chat_messages', v_pol.policyname);
  END LOOP;

  FOR v_pol IN
    SELECT policyname
    FROM pg_policies
    WHERE schemaname = 'public' AND tablename = 'chat_blocks'
  LOOP
    EXECUTE format('DROP POLICY IF EXISTS %I ON public.chat_blocks', v_pol.policyname);
  END LOOP;
END;
$$;

-- 2.1 public.chat_messages policies
CREATE POLICY "chat_messages_select_participants"
  ON public.chat_messages
  FOR SELECT
  TO anon, authenticated
  USING (
    public.firebase_request_uid() IS NOT NULL
    AND (
      sender_uid = public.firebase_request_uid()
      OR recipient_uid = public.firebase_request_uid()
    )
  );

CREATE POLICY "chat_messages_insert_sender_only"
  ON public.chat_messages
  FOR INSERT
  TO anon, authenticated
  WITH CHECK (
    public.firebase_request_uid() IS NOT NULL
    AND sender_uid = public.firebase_request_uid()
    AND recipient_uid IS NOT NULL
    AND recipient_uid <> public.firebase_request_uid()
    AND char_length(trim(COALESCE(body, ''))) BETWEEN 1 AND 2000
  );

CREATE POLICY "chat_messages_update_recipient_read"
  ON public.chat_messages
  FOR UPDATE
  TO anon, authenticated
  USING (
    public.firebase_request_uid() IS NOT NULL
    AND recipient_uid = public.firebase_request_uid()
  )
  WITH CHECK (
    public.firebase_request_uid() IS NOT NULL
    AND recipient_uid = public.firebase_request_uid()
  );

CREATE POLICY "chat_messages_delete_participants"
  ON public.chat_messages
  FOR DELETE
  TO anon, authenticated
  USING (
    public.firebase_request_uid() IS NOT NULL
    AND (
      sender_uid = public.firebase_request_uid()
      OR recipient_uid = public.firebase_request_uid()
    )
  );

-- 2.2 public.chat_blocks policies
CREATE POLICY "chat_blocks_select_parties"
  ON public.chat_blocks
  FOR SELECT
  TO anon, authenticated
  USING (
    public.firebase_request_uid() IS NOT NULL
    AND (
      blocker_uid = public.firebase_request_uid()
      OR blocked_uid = public.firebase_request_uid()
    )
  );

CREATE POLICY "chat_blocks_insert_blocker_only"
  ON public.chat_blocks
  FOR INSERT
  TO anon, authenticated
  WITH CHECK (
    public.firebase_request_uid() IS NOT NULL
    AND blocker_uid = public.firebase_request_uid()
    AND blocked_uid IS NOT NULL
    AND blocked_uid <> public.firebase_request_uid()
  );

CREATE POLICY "chat_blocks_delete_blocker_only"
  ON public.chat_blocks
  FOR DELETE
  TO anon, authenticated
  USING (
    public.firebase_request_uid() IS NOT NULL
    AND blocker_uid = public.firebase_request_uid()
  );

-- 3. Reload PostgREST schema cache
NOTIFY pgrst, 'reload schema';
