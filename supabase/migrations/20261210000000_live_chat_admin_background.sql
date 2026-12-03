-- ============================================================================
-- Taaruf Live Public Chat — Admin-Controlled Global Chat Background
-- Version: 20261210000000
--
-- Independent, idempotent migration (safe to re-run):
--   * Creates `public.live_chat_theme` (single global row `id = 'global'`)
--     storing `bg_type` ('default' | 'color' | 'image'), `bg_color_key`,
--     and `bg_image_url`.
--   * Allows `SELECT` for `anon, authenticated` so every user & guest sees
--     the admin's chosen chat background in real time.
--   * Restricts `INSERT` and `UPDATE` strictly to verified admins via
--     `public.is_admin()` (supports Firebase JWTs on both `anon` and
--     `authenticated` PostgREST roles).
--   * Adds `public.live_chat_theme` to `supabase_realtime` publication.
--   * Reloads PostgREST schema cache (`NOTIFY pgrst, 'reload schema'`).
-- ============================================================================

CREATE TABLE IF NOT EXISTS public.live_chat_theme (
  id TEXT PRIMARY KEY DEFAULT 'global' CHECK (id = 'global'),
  bg_type TEXT NOT NULL DEFAULT 'default' CHECK (bg_type IN ('default', 'color', 'image')),
  bg_color_key TEXT NOT NULL DEFAULT 'default',
  bg_image_url TEXT NULL CHECK (bg_image_url IS NULL OR bg_image_url ~* '^https?://'),
  updated_by_uid TEXT NULL,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

INSERT INTO public.live_chat_theme (id, bg_type, bg_color_key, bg_image_url)
VALUES ('global', 'default', 'default', NULL)
ON CONFLICT (id) DO NOTHING;

ALTER TABLE public.live_chat_theme ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "live_chat_theme_select_all" ON public.live_chat_theme;
CREATE POLICY "live_chat_theme_select_all"
  ON public.live_chat_theme
  FOR SELECT
  TO anon, authenticated
  USING (true);

DROP POLICY IF EXISTS "live_chat_theme_insert_admin_only" ON public.live_chat_theme;
CREATE POLICY "live_chat_theme_insert_admin_only"
  ON public.live_chat_theme
  FOR INSERT
  TO anon, authenticated
  WITH CHECK (public.is_admin());

DROP POLICY IF EXISTS "live_chat_theme_update_admin_only" ON public.live_chat_theme;
CREATE POLICY "live_chat_theme_update_admin_only"
  ON public.live_chat_theme
  FOR UPDATE
  TO anon, authenticated
  USING (public.is_admin())
  WITH CHECK (public.is_admin());

GRANT USAGE ON SCHEMA public TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.is_admin() TO anon, authenticated;

REVOKE ALL ON public.live_chat_theme FROM PUBLIC;
REVOKE DELETE ON public.live_chat_theme FROM anon, authenticated;
GRANT SELECT, INSERT, UPDATE ON public.live_chat_theme TO anon, authenticated;

ALTER TABLE public.live_chat_theme REPLICA IDENTITY FULL;

DO $$
BEGIN
  IF EXISTS (SELECT 1 FROM pg_publication WHERE pubname = 'supabase_realtime') THEN
    IF NOT EXISTS (
      SELECT 1
      FROM pg_publication_tables
      WHERE pubname = 'supabase_realtime'
        AND schemaname = 'public'
        AND tablename = 'live_chat_theme'
    ) THEN
      ALTER PUBLICATION supabase_realtime ADD TABLE public.live_chat_theme;
    END IF;
  END IF;
END;
$$;

NOTIFY pgrst, 'reload schema';
