-- ============================================================================
-- Taaruf Live Public Chat — Supabase Table, RLS, Grants & Realtime Sync
-- Version: 20261205000000
--
-- Independent, idempotent migration (safe to re-run):
--   * Creates `public.live_chat_messages` for MinimizedLiveChatCard and
--     FullScreenLiveChatOverlay real-time cross-device synchronization.
--   * Allows SELECT and validated INSERT for `anon` and `authenticated`.
--   * Denies UPDATE and DELETE from client roles.
--   * Adds table to `supabase_realtime` publication with REPLICA IDENTITY FULL.
--   * Reloads PostgREST schema cache (`NOTIFY pgrst, 'reload schema'`).
-- ============================================================================

CREATE TABLE IF NOT EXISTS public.live_chat_messages (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  sender_id TEXT NOT NULL CHECK (char_length(trim(sender_id)) BETWEEN 1 AND 128),
  sender_name TEXT NOT NULL DEFAULT 'عضو' CHECK (char_length(trim(sender_name)) BETWEEN 1 AND 60),
  sender_flag TEXT NOT NULL DEFAULT '' CHECK (char_length(sender_flag) <= 16),
  text TEXT NOT NULL CHECK (char_length(trim(text)) BETWEEN 1 AND 500),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_live_chat_messages_created_at
  ON public.live_chat_messages (created_at DESC);

ALTER TABLE public.live_chat_messages ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "live_chat_messages_select_all" ON public.live_chat_messages;
CREATE POLICY "live_chat_messages_select_all"
  ON public.live_chat_messages
  FOR SELECT
  TO anon, authenticated
  USING (true);

DROP POLICY IF EXISTS "live_chat_messages_insert_validated" ON public.live_chat_messages;
CREATE POLICY "live_chat_messages_insert_validated"
  ON public.live_chat_messages
  FOR INSERT
  TO anon, authenticated
  WITH CHECK (
    char_length(trim(sender_id)) BETWEEN 1 AND 128
    AND char_length(trim(sender_name)) BETWEEN 1 AND 60
    AND char_length(trim(text)) BETWEEN 1 AND 500
  );

GRANT USAGE ON SCHEMA public TO anon, authenticated;
REVOKE ALL ON public.live_chat_messages FROM PUBLIC;
REVOKE UPDATE, DELETE ON public.live_chat_messages FROM anon, authenticated;
GRANT SELECT, INSERT ON public.live_chat_messages TO anon, authenticated;

ALTER TABLE public.live_chat_messages REPLICA IDENTITY FULL;

DO $$
BEGIN
  IF EXISTS (SELECT 1 FROM pg_publication WHERE pubname = 'supabase_realtime') THEN
    IF NOT EXISTS (
      SELECT 1
      FROM pg_publication_tables
      WHERE pubname = 'supabase_realtime'
        AND schemaname = 'public'
        AND tablename = 'live_chat_messages'
    ) THEN
      ALTER PUBLICATION supabase_realtime ADD TABLE public.live_chat_messages;
    END IF;
  END IF;
END;
$$;

NOTIFY pgrst, 'reload schema';
