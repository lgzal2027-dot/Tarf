-- ============================================================================
-- Taaruf Admin Control Center - Database Schema & Row Level Security (RLS)
-- Compatible with Firebase Auth Third-Party JWT integration in Supabase.
-- Idempotent migration: safe to run multiple times without dropping existing data.
-- ============================================================================

-- 1. Helper functions extracting verified Firebase Auth JWT claims
CREATE OR REPLACE FUNCTION public.firebase_uid()
RETURNS text
LANGUAGE sql
STABLE
AS $$
  SELECT COALESCE(
    nullif(current_setting('request.jwt.claims', true)::jsonb ->> 'sub', ''),
    nullif(current_setting('request.jwt.claims', true)::jsonb ->> 'user_id', '')
  );
$$;

CREATE OR REPLACE FUNCTION public.firebase_email()
RETURNS text
LANGUAGE sql
STABLE
AS $$
  SELECT lower(
    COALESCE(current_setting('request.jwt.claims', true)::jsonb ->> 'email', '')
  );
$$;

CREATE OR REPLACE FUNCTION public.firebase_email_verified()
RETURNS boolean
LANGUAGE sql
STABLE
AS $$
  SELECT COALESCE(
    (current_setting('request.jwt.claims', true)::jsonb ->> 'email_verified')::boolean,
    false
  );
$$;

CREATE OR REPLACE FUNCTION public.firebase_admin_claim()
RETURNS boolean
LANGUAGE sql
STABLE
AS $$
  SELECT COALESCE(
    (current_setting('request.jwt.claims', true)::jsonb ->> 'admin')::boolean,
    false
  );
$$;

-- 2. Admin registry table (cannot be self-assigned by regular users)
CREATE TABLE IF NOT EXISTS public.admin_users (
  uid text PRIMARY KEY,
  email text NOT NULL,
  role text NOT NULL DEFAULT 'super_admin' CHECK (role IN ('super_admin', 'admin')),
  is_active boolean NOT NULL DEFAULT true,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);

ALTER TABLE public.admin_users ENABLE ROW LEVEL SECURITY;

-- Verified admin check:
-- Grants admin privileges ONLY when:
--  (a) Firebase JWT carries verified custom claim admin=true, OR
--  (b) Firebase JWT carries verified bootstrap admin email lgzal2027@gmail.com, OR
--  (c) Firebase UID is listed as active in public.admin_users.
CREATE OR REPLACE FUNCTION public.is_admin()
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
  SELECT
    public.firebase_uid() IS NOT NULL
    AND (
      public.firebase_admin_claim() = true
      OR (
        public.firebase_email() = 'lgzal2027@gmail.com'
        AND public.firebase_email_verified() = true
      )
      OR EXISTS (
        SELECT 1
        FROM public.admin_users au
        WHERE au.uid = public.firebase_uid()
          AND au.is_active = true
      )
    );
$$;

-- Prevent regular users from reading or modifying admin_users (no privilege escalation)
DROP POLICY IF EXISTS "admin_users_select_admin_only" ON public.admin_users;
CREATE POLICY "admin_users_select_admin_only"
  ON public.admin_users
  FOR SELECT
  USING (public.is_admin());

DROP POLICY IF EXISTS "admin_users_manage_admin_only" ON public.admin_users;
CREATE POLICY "admin_users_manage_admin_only"
  ON public.admin_users
  FOR ALL
  USING (public.is_admin())
  WITH CHECK (public.is_admin());

-- 3. Global application design & configuration settings (Header, Smart Frame, Ticker)
-- setting_key conventions:
--   'header'          (is_published = true)  -> published header + frame config visible to ALL users
--   'header_draft'    (is_published = false) -> admin-only draft
--   'header_previous' (is_published = false) -> automatic backup before last publish
--   'ticker'          (is_published = true)  -> published ticker config visible to ALL users
--   'ticker_draft'    (is_published = false) -> admin-only draft
--   'ticker_previous' (is_published = false) -> automatic backup before last publish
CREATE TABLE IF NOT EXISTS public.app_design_settings (
  setting_key text PRIMARY KEY CHECK (setting_key ~ '^[a-z0-9_]{2,64}$'),
  is_published boolean NOT NULL DEFAULT false,
  config jsonb NOT NULL DEFAULT '{}'::jsonb,
  version integer NOT NULL DEFAULT 1 CHECK (version >= 1),
  updated_by_uid text NOT NULL DEFAULT '',
  updated_at timestamptz NOT NULL DEFAULT now()
);

ALTER TABLE public.app_design_settings ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "app_design_settings_public_read_published" ON public.app_design_settings;
CREATE POLICY "app_design_settings_public_read_published"
  ON public.app_design_settings
  FOR SELECT
  USING (is_published = true OR public.is_admin());

DROP POLICY IF EXISTS "app_design_settings_admin_insert" ON public.app_design_settings;
CREATE POLICY "app_design_settings_admin_insert"
  ON public.app_design_settings
  FOR INSERT
  WITH CHECK (public.is_admin() AND updated_by_uid = public.firebase_uid());

DROP POLICY IF EXISTS "app_design_settings_admin_update" ON public.app_design_settings;
CREATE POLICY "app_design_settings_admin_update"
  ON public.app_design_settings
  FOR UPDATE
  USING (public.is_admin())
  WITH CHECK (public.is_admin() AND updated_by_uid = public.firebase_uid());

DROP POLICY IF EXISTS "app_design_settings_admin_delete" ON public.app_design_settings;
CREATE POLICY "app_design_settings_admin_delete"
  ON public.app_design_settings
  FOR DELETE
  USING (public.is_admin());

-- 4. Smart Header Frame Assets (retains both original and reconstructed/processed versions)
CREATE TABLE IF NOT EXISTS public.header_frame_assets (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  original_path text NOT NULL,
  original_url text NOT NULL,
  processed_path text NOT NULL,
  processed_url text NOT NULL,
  detected_part text NOT NULL DEFAULT 'FULL_FRAME',
  description_hint text NOT NULL DEFAULT '',
  nine_slice_insets jsonb NOT NULL DEFAULT '{"left":0.2,"top":0.25,"right":0.2,"bottom":0.25}'::jsonb,
  tint_color_hex text,
  opacity double precision NOT NULL DEFAULT 1.0 CHECK (opacity >= 0.05 AND opacity <= 1.0),
  thickness_scale double precision NOT NULL DEFAULT 1.0 CHECK (thickness_scale >= 0.4 AND thickness_scale <= 2.5),
  is_active boolean NOT NULL DEFAULT false,
  created_by_uid text NOT NULL,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);

ALTER TABLE public.header_frame_assets ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "header_frame_assets_read_active_or_admin" ON public.header_frame_assets;
CREATE POLICY "header_frame_assets_read_active_or_admin"
  ON public.header_frame_assets
  FOR SELECT
  USING (is_active = true OR public.is_admin());

DROP POLICY IF EXISTS "header_frame_assets_admin_write" ON public.header_frame_assets;
CREATE POLICY "header_frame_assets_admin_write"
  ON public.header_frame_assets
  FOR ALL
  USING (public.is_admin())
  WITH CHECK (public.is_admin() AND created_by_uid = public.firebase_uid());

-- 5. Extend existing public.ads table with Admin Control Center columns (non-destructive)
ALTER TABLE public.ads
  ADD COLUMN IF NOT EXISTS description text NOT NULL DEFAULT '',
  ADD COLUMN IF NOT EXISTS placement text NOT NULL DEFAULT 'FEED',
  ADD COLUMN IF NOT EXISTS is_active boolean NOT NULL DEFAULT true,
  ADD COLUMN IF NOT EXISTS display_order integer NOT NULL DEFAULT 0,
  ADD COLUMN IF NOT EXISTS starts_at timestamptz,
  ADD COLUMN IF NOT EXISTS ends_at timestamptz;

CREATE INDEX IF NOT EXISTS idx_ads_display_order_created
  ON public.ads (display_order ASC, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_ads_active_placement
  ON public.ads (is_active, placement);

-- Harden and expand public.ads RLS so regular users see active scheduled ads,
-- owners can manage their own ads, and verified admins have full control over all ads.
ALTER TABLE public.ads ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "ads_select_public_or_owner_or_admin" ON public.ads;
CREATE POLICY "ads_select_public_or_owner_or_admin"
  ON public.ads
  FOR SELECT
  USING (
    public.is_admin()
    OR owner_uid = public.firebase_uid()
    OR (
      is_active = true
      AND (starts_at IS NULL OR starts_at <= now())
      AND (ends_at IS NULL OR ends_at >= now())
    )
  );

DROP POLICY IF EXISTS "ads_insert_owner_or_admin" ON public.ads;
CREATE POLICY "ads_insert_owner_or_admin"
  ON public.ads
  FOR INSERT
  WITH CHECK (
    public.is_admin()
    OR (
      public.firebase_uid() IS NOT NULL
      AND owner_uid = public.firebase_uid()
      AND is_verified = false
    )
  );

DROP POLICY IF EXISTS "ads_update_owner_or_admin" ON public.ads;
CREATE POLICY "ads_update_owner_or_admin"
  ON public.ads
  FOR UPDATE
  USING (
    public.is_admin()
    OR (public.firebase_uid() IS NOT NULL AND owner_uid = public.firebase_uid())
  )
  WITH CHECK (
    public.is_admin()
    OR (public.firebase_uid() IS NOT NULL AND owner_uid = public.firebase_uid())
  );

DROP POLICY IF EXISTS "ads_delete_owner_or_admin" ON public.ads;
CREATE POLICY "ads_delete_owner_or_admin"
  ON public.ads
  FOR DELETE
  USING (
    public.is_admin()
    OR (public.firebase_uid() IS NOT NULL AND owner_uid = public.firebase_uid())
  );

-- 6. Supabase Storage RLS policies for admin design assets under public-assets/admin/*
DROP POLICY IF EXISTS "public_assets_admin_read" ON storage.objects;
CREATE POLICY "public_assets_admin_read"
  ON storage.objects
  FOR SELECT
  USING (
    bucket_id = 'public-assets'
    AND (storage.foldername(name))[1] = 'admin'
  );

DROP POLICY IF EXISTS "public_assets_admin_insert" ON storage.objects;
CREATE POLICY "public_assets_admin_insert"
  ON storage.objects
  FOR INSERT
  WITH CHECK (
    bucket_id = 'public-assets'
    AND (storage.foldername(name))[1] = 'admin'
    AND public.is_admin()
  );

DROP POLICY IF EXISTS "public_assets_admin_update" ON storage.objects;
CREATE POLICY "public_assets_admin_update"
  ON storage.objects
  FOR UPDATE
  USING (
    bucket_id = 'public-assets'
    AND (storage.foldername(name))[1] = 'admin'
    AND public.is_admin()
  )
  WITH CHECK (
    bucket_id = 'public-assets'
    AND (storage.foldername(name))[1] = 'admin'
    AND public.is_admin()
  );

DROP POLICY IF EXISTS "public_assets_admin_delete" ON storage.objects;
CREATE POLICY "public_assets_admin_delete"
  ON storage.objects
  FOR DELETE
  USING (
    bucket_id = 'public-assets'
    AND (storage.foldername(name))[1] = 'admin'
    AND public.is_admin()
  );
