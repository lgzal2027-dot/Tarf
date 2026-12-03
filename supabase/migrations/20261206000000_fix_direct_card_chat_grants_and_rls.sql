-- ============================================================================
-- Taaruf Direct Card Chat — Fix Grants & Firebase-JWT RLS for
-- `public.chat_messages` and `public.chat_blocks`
-- Version: 20261206000000
--
-- Independent, idempotent migration (safe to re-run, preserves all existing data):
--   * Ensures `public.chat_messages` and `public.chat_blocks` exist without
--     dropping or altering existing rows.
--   * Grants least-privilege table & sequence access to `authenticated` ONLY
--     (fixes HTTP 401 "permission denied for table chat_messages / chat_blocks").
--   * Replaces any legacy policies (which may fail casting Firebase UIDs with
--     `auth.uid()`) with strict participant-only RLS policies powered by
--     `public.firebase_request_uid()`.
--   * Reloads PostgREST schema cache (`NOTIFY pgrst, 'reload schema'`).
-- ============================================================================

-- 1. Ensure tables exist (non-destructive if already created)
CREATE TABLE IF NOT EXISTS public.chat_messages (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  ad_id TEXT NOT NULL,
  sender_uid TEXT NOT NULL,
  recipient_uid TEXT NOT NULL,
  sender_name TEXT NOT NULL DEFAULT '',
  body TEXT NOT NULL,
  is_read BOOLEAN NOT NULL DEFAULT false,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

ALTER TABLE public.chat_messages
  ADD COLUMN IF NOT EXISTS sender_name TEXT NOT NULL DEFAULT '',
  ADD COLUMN IF NOT EXISTS is_read BOOLEAN NOT NULL DEFAULT false;

CREATE INDEX IF NOT EXISTS idx_chat_messages_ad_created
  ON public.chat_messages (ad_id, created_at ASC);

CREATE INDEX IF NOT EXISTS idx_chat_messages_sender_uid
  ON public.chat_messages (sender_uid, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_chat_messages_recipient_uid
  ON public.chat_messages (recipient_uid, created_at DESC);

CREATE TABLE IF NOT EXISTS public.chat_blocks (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  blocker_uid TEXT NOT NULL,
  blocked_uid TEXT NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT chat_blocks_distinct_users CHECK (blocker_uid <> blocked_uid),
  CONSTRAINT chat_blocks_unique_pair UNIQUE (blocker_uid, blocked_uid)
);

CREATE INDEX IF NOT EXISTS idx_chat_blocks_blocker
  ON public.chat_blocks (blocker_uid);

CREATE INDEX IF NOT EXISTS idx_chat_blocks_blocked
  ON public.chat_blocks (blocked_uid);

-- 2. Enable RLS and replace any legacy/incompatible policies cleanly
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

-- 3. Strict participant-only RLS policies using `public.firebase_request_uid()`
-- 3.1 chat_messages
CREATE POLICY "chat_messages_select_participants"
  ON public.chat_messages
  FOR SELECT
  TO authenticated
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
  TO authenticated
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
  TO authenticated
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
  TO authenticated
  USING (
    public.firebase_request_uid() IS NOT NULL
    AND (
      sender_uid = public.firebase_request_uid()
      OR recipient_uid = public.firebase_request_uid()
    )
  );

-- 3.2 chat_blocks
CREATE POLICY "chat_blocks_select_parties"
  ON public.chat_blocks
  FOR SELECT
  TO authenticated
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
  TO authenticated
  WITH CHECK (
    public.firebase_request_uid() IS NOT NULL
    AND blocker_uid = public.firebase_request_uid()
    AND blocked_uid IS NOT NULL
    AND blocked_uid <> public.firebase_request_uid()
  );

CREATE POLICY "chat_blocks_delete_blocker_only"
  ON public.chat_blocks
  FOR DELETE
  TO authenticated
  USING (
    public.firebase_request_uid() IS NOT NULL
    AND blocker_uid = public.firebase_request_uid()
  );

-- 4. Explicit least-privilege table & sequence grants
GRANT USAGE ON SCHEMA public TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.firebase_request_uid() TO anon, authenticated;

REVOKE ALL ON public.chat_messages FROM PUBLIC, anon;
GRANT SELECT, INSERT, UPDATE, DELETE ON public.chat_messages TO authenticated;

REVOKE ALL ON public.chat_blocks FROM PUBLIC, anon;
GRANT SELECT, INSERT, DELETE ON public.chat_blocks TO authenticated;

GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO authenticated;

-- 5. Reload PostgREST schema cache
NOTIFY pgrst, 'reload schema';
