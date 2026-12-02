-- ============================================================================
-- Taaruf Public Chat — Fix RPC Grants & Guest Chat Access (20261203)
--
-- Independent, idempotent migration (safe to re-run any number of times).
--  * Does NOT drop or modify any table, column, or function body.
--  * Every GRANT/REVOKE is guarded with to_regprocedure(...) so the file never
--    fails if an older migration was skipped on a given environment.
--  * storage.objects policies are attempted inside a safe block that only
--    emits a NOTICE on insufficient_privilege (hosted Supabase ownership).
--
-- Signatures verified against:
--   20261130_public_and_private_member_chat.sql
--   20261201_public_chat_v2_presence_requests_retention.sql
--   20261202_public_chat_v3_member_identity_auth.sql
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 1. Schema usage for API roles
-- ----------------------------------------------------------------------------
GRANT USAGE ON SCHEMA public TO anon, authenticated;

-- ----------------------------------------------------------------------------
-- 2. Helper validation functions -> anon, authenticated
--    (pure/stable helpers; they expose no data and are called inside RPCs)
-- ----------------------------------------------------------------------------
DO $$
DECLARE
  v_sig TEXT;
  v_helpers TEXT[] := ARRAY[
    'public.firebase_request_uid()',
    'public.normalize_chat_nickname(text)',
    'public.validate_public_chat_nickname(text)',
    'public.validate_chat_message_body(text, integer)',
    'public.validate_chat_color_key(text)',
    'public.validate_safe_avatar_url(text)'
  ];
BEGIN
  FOREACH v_sig IN ARRAY v_helpers LOOP
    IF to_regprocedure(v_sig) IS NOT NULL THEN
      EXECUTE format('GRANT EXECUTE ON FUNCTION %s TO anon, authenticated', v_sig);
    ELSE
      RAISE NOTICE 'تخطي الدالة المساعدة غير الموجودة: %', v_sig;
    END IF;
  END LOOP;
END;
$$;

-- ----------------------------------------------------------------------------
-- 3. Registered-member RPCs -> authenticated ONLY
--    REVOKE from PUBLIC (and anon, matching 20261202 hardening) then GRANT.
--    A member RPC must never be callable with only the anon/publishable key.
-- ----------------------------------------------------------------------------
DO $$
DECLARE
  v_sig TEXT;
  v_member_rpcs TEXT[] := ARRAY[
    'public.upsert_member_chat_settings_v2(text, text, text)',
    'public.get_or_upsert_member_chat_settings(text, text)',
    'public.send_public_chat_message_member_v2(text, text, text, text)',
    'public.send_public_chat_message_member(text, text, text, text)',
    'public.get_or_create_private_member_conversation(text, text, text, text, text)',
    'public.send_private_member_message(uuid, text, text)',
    'public.create_private_chat_request(text, text, text, text, text)',
    'public.respond_private_chat_request(uuid, boolean)',
    'public.send_private_member_message_v2(uuid, text, text)',
    'public.mark_private_conversation_read(uuid)',
    'public.get_private_chat_inbox()'
  ];
BEGIN
  FOREACH v_sig IN ARRAY v_member_rpcs LOOP
    IF to_regprocedure(v_sig) IS NOT NULL THEN
      EXECUTE format('REVOKE ALL ON FUNCTION %s FROM PUBLIC', v_sig);
      EXECUTE format('REVOKE ALL ON FUNCTION %s FROM anon', v_sig);
      EXECUTE format('GRANT EXECUTE ON FUNCTION %s TO authenticated', v_sig);
    ELSE
      RAISE NOTICE 'تخطي دالة العضو غير الموجودة: %', v_sig;
    END IF;
  END LOOP;
END;
$$;

-- ----------------------------------------------------------------------------
-- 4. Guest RPCs -> anon, authenticated
--    Guests are verified server-side by (session_id, session_token) pair.
-- ----------------------------------------------------------------------------
DO $$
DECLARE
  v_sig TEXT;
  v_guest_rpcs TEXT[] := ARRAY[
    'public.upsert_public_chat_guest_session(uuid, text, text)',
    'public.send_public_chat_message_guest(uuid, text, text, text, text)',
    'public.upsert_public_chat_guest_session_v2(uuid, text, text, text, text, text)',
    'public.send_public_chat_message_guest_v2(uuid, text, text, text)'
  ];
BEGIN
  FOREACH v_sig IN ARRAY v_guest_rpcs LOOP
    IF to_regprocedure(v_sig) IS NOT NULL THEN
      EXECUTE format('REVOKE ALL ON FUNCTION %s FROM PUBLIC', v_sig);
      EXECUTE format('GRANT EXECUTE ON FUNCTION %s TO anon, authenticated', v_sig);
    ELSE
      RAISE NOTICE 'تخطي دالة الزائر غير الموجودة: %', v_sig;
    END IF;
  END LOOP;
END;
$$;

-- Internal maintenance functions stay server-only (never client-callable).
DO $$
BEGIN
  IF to_regprocedure('public.enqueue_and_purge_temp_chat_storage(text, text)') IS NOT NULL THEN
    REVOKE ALL ON FUNCTION public.enqueue_and_purge_temp_chat_storage(TEXT, TEXT) FROM PUBLIC, anon, authenticated;
  END IF;
  IF to_regprocedure('public.cleanup_expired_guest_chat_sessions()') IS NOT NULL THEN
    REVOKE ALL ON FUNCTION public.cleanup_expired_guest_chat_sessions() FROM PUBLIC, anon, authenticated;
  END IF;
END;
$$;

-- ----------------------------------------------------------------------------
-- 5. Storage policies for temporary guest avatars
--    bucket: public-assets   prefix: chat-guests/   types: jpg/jpeg/png/webp
--    Safe block: if the migration role does not own storage.objects, only a
--    NOTICE is raised; add the policy manually from Dashboard > Storage.
-- ----------------------------------------------------------------------------
DO $$
BEGIN
  IF EXISTS (SELECT 1 FROM pg_tables WHERE schemaname = 'storage' AND tablename = 'objects') THEN
    DROP POLICY IF EXISTS "public_chat_guest_avatar_upload" ON storage.objects;
    CREATE POLICY "public_chat_guest_avatar_upload"
      ON storage.objects
      FOR INSERT
      TO anon, authenticated
      WITH CHECK (
        bucket_id = 'public-assets'
        AND name LIKE 'chat-guests/%'
        AND lower(storage.extension(name)) IN ('jpg', 'jpeg', 'png', 'webp')
      );

    DROP POLICY IF EXISTS "public_chat_guest_avatar_select" ON storage.objects;
    CREATE POLICY "public_chat_guest_avatar_select"
      ON storage.objects
      FOR SELECT
      TO anon, authenticated
      USING (
        bucket_id = 'public-assets'
        AND name LIKE 'chat-guests/%'
      );
  ELSE
    RAISE NOTICE 'جدول storage.objects غير موجود - تخطي سياسات صور الزوار';
  END IF;
EXCEPTION
  WHEN insufficient_privilege THEN
    RAISE NOTICE 'تخطي سياسات storage.objects لعدم ملكية الجدول - أضفها من لوحة Storage';
END;
$$;

-- ----------------------------------------------------------------------------
-- 6. Reload PostgREST schema cache so new grants are visible immediately
--    (avoids stale PGRST202 "Could not find the function" responses).
-- ----------------------------------------------------------------------------
NOTIFY pgrst, 'reload schema';
