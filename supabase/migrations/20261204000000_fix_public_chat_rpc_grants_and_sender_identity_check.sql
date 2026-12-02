-- ============================================================================
-- Taaruf Public Chat — Fix RPC Execute Grants & Sender Identity Check Constraint
-- Version: 20261204000000
--
-- Independent, idempotent corrective migration (safe to re-run):
--   1. Strictly verifies & applies least-privilege EXECUTE grants on all
--      public/private chat RPCs (fails loudly if any required RPC is missing
--      or has a mismatched signature; never silently skips required RPCs).
--   2. Resolves the conflict between `public_chat_messages.guest_session_id`
--      (`ON DELETE SET NULL`) and `public_chat_sender_identity_check` when
--      `cleanup_expired_guest_chat_sessions()` removes expired guest sessions:
--      - Historical guest messages remain preserved with `guest_session_id = NULL`
--        and `sender_type = 'guest'`, `sender_uid IS NULL`.
--      - A dedicated BEFORE INSERT trigger still strictly rejects any NEW
--        guest message inserted without a non-null, FK-verified `guest_session_id`.
--      - Registered member messages still strictly require non-empty `sender_uid`
--        and `guest_session_id IS NULL`.
--   3. Preserves all existing data, tables, RLS policies, Storage settings, and
--      unrelated features untouched.
--   4. Reloads the PostgREST schema cache (`NOTIFY pgrst, 'reload schema'`).
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 1. Fix `public_chat_sender_identity_check` & add BEFORE INSERT guard
-- ----------------------------------------------------------------------------

-- 1.1 Replace the CHECK constraint so historical guest messages remain valid
--     when `public_chat_sessions` expires and `ON DELETE SET NULL` sets
--     `guest_session_id = NULL`, while still strictly enforcing:
--       - guest rows NEVER have `sender_uid`
--       - registered rows ALWAYS have non-empty `sender_uid` and NEVER have `guest_session_id`
ALTER TABLE public.public_chat_messages
  DROP CONSTRAINT IF EXISTS public_chat_sender_identity_check;

ALTER TABLE public.public_chat_messages
  ADD CONSTRAINT public_chat_sender_identity_check CHECK (
    (sender_type = 'guest' AND sender_uid IS NULL)
    OR
    (sender_type = 'registered' AND sender_uid IS NOT NULL AND length(trim(sender_uid)) > 0 AND guest_session_id IS NULL)
  );

-- 1.2 Enforce at INSERT time that EVERY NEW guest message MUST carry a non-null
--     `guest_session_id` (and the FK to `public_chat_sessions(session_id)` guarantees
--     that the session exists; RPCs additionally verify the SHA-256 `session_token`).
--     Because this trigger fires only BEFORE INSERT, subsequent `ON DELETE SET NULL`
--     updates during `cleanup_expired_guest_chat_sessions()` succeed cleanly without
--     deleting historical messages.
CREATE OR REPLACE FUNCTION public.enforce_public_chat_insert_identity()
RETURNS TRIGGER
LANGUAGE plpgsql
SET search_path = public
AS $$
BEGIN
  IF NEW.sender_type = 'guest' THEN
    IF NEW.sender_uid IS NOT NULL THEN
      RAISE EXCEPTION 'رسالة الزائر لا يمكن أن تحمل معرّف عضو مسجل (sender_uid).';
    END IF;
    IF NEW.guest_session_id IS NULL THEN
      RAISE EXCEPTION 'لا يمكن إنشاء رسالة زائر جديدة بدون جلسة زائر صالحة (guest_session_id).';
    END IF;
  ELSIF NEW.sender_type = 'registered' THEN
    IF NEW.sender_uid IS NULL OR length(trim(NEW.sender_uid)) = 0 THEN
      RAISE EXCEPTION 'لا يمكن إنشاء رسالة عضو مسجل بدون معرّف مستخدم صالح (sender_uid).';
    END IF;
    IF NEW.guest_session_id IS NOT NULL THEN
      RAISE EXCEPTION 'رسالة العضو المسجل لا يمكن أن تحمل معرّف جلسة زائر (guest_session_id).';
    END IF;
  ELSE
    RAISE EXCEPTION 'نوع مرسل الرسالة غير صالح: %', NEW.sender_type;
  END IF;

  RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_enforce_public_chat_insert_identity ON public.public_chat_messages;
CREATE TRIGGER trg_enforce_public_chat_insert_identity
  BEFORE INSERT ON public.public_chat_messages
  FOR EACH ROW
  EXECUTE FUNCTION public.enforce_public_chat_insert_identity();

-- ----------------------------------------------------------------------------
-- 2. Strict, Verified Least-Privilege RPC Grants (NO silent skipping)
-- ----------------------------------------------------------------------------

GRANT USAGE ON SCHEMA public TO anon, authenticated;

DO $$
DECLARE
  v_sig TEXT;

  -- Helper validation functions (pure/stable helpers invoked by RPCs)
  v_helper_funcs TEXT[] := ARRAY[
    'public.firebase_request_uid()',
    'public.normalize_chat_nickname(text)',
    'public.validate_public_chat_nickname(text)',
    'public.validate_chat_message_body(text, integer)',
    'public.validate_chat_color_key(text)',
    'public.validate_safe_avatar_url(text)'
  ];

  -- Guest-callable RPCs (v1 + v2): anon & authenticated allowed; PUBLIC revoked
  v_guest_rpcs TEXT[] := ARRAY[
    'public.upsert_public_chat_guest_session(uuid, text, text)',
    'public.send_public_chat_message_guest(uuid, text, text, text, text)',
    'public.upsert_public_chat_guest_session_v2(uuid, text, text, text, text, text)',
    'public.send_public_chat_message_guest_v2(uuid, text, text, text)'
  ];

  -- Registered-member-only RPCs (v1 + v2 + v3): authenticated ONLY; PUBLIC & anon strictly revoked
  v_member_rpcs TEXT[] := ARRAY[
    'public.send_public_chat_message_member(text, text, text, text)',
    'public.get_or_create_private_member_conversation(text, text, text, text, text)',
    'public.send_private_member_message(uuid, text, text)',
    'public.get_or_upsert_member_chat_settings(text, text)',
    'public.send_public_chat_message_member_v2(text, text, text, text)',
    'public.create_private_chat_request(text, text, text, text, text)',
    'public.respond_private_chat_request(uuid, boolean)',
    'public.send_private_member_message_v2(uuid, text, text)',
    'public.mark_private_conversation_read(uuid)',
    'public.get_private_chat_inbox()',
    'public.upsert_member_chat_settings_v2(text, text, text)'
  ];

  -- Internal maintenance & trigger functions: NEVER callable by PUBLIC, anon, or authenticated
  v_internal_funcs TEXT[] := ARRAY[
    'public.enqueue_and_purge_temp_chat_storage(text, text)',
    'public.cleanup_expired_guest_chat_sessions()',
    'public.enforce_public_chat_40_message_limit()',
    'public.enforce_private_chat_40_message_limit()',
    'public.enforce_public_chat_insert_identity()'
  ];
BEGIN
  -- 2.1 Verify and grant helper functions
  FOREACH v_sig IN ARRAY v_helper_funcs LOOP
    IF to_regprocedure(v_sig) IS NULL THEN
      RAISE EXCEPTION 'دالة مساعدة مطلوبة غير موجودة أو توقيعها غير مطابق: %', v_sig;
    END IF;
    EXECUTE format('REVOKE ALL ON FUNCTION %s FROM PUBLIC', v_sig);
    EXECUTE format('GRANT EXECUTE ON FUNCTION %s TO anon, authenticated', v_sig);
  END LOOP;

  -- 2.2 Verify and grant guest RPCs (anon, authenticated)
  FOREACH v_sig IN ARRAY v_guest_rpcs LOOP
    IF to_regprocedure(v_sig) IS NULL THEN
      RAISE EXCEPTION 'دالة RPC للزوار غير موجودة أو توقيعها غير مطابق: %', v_sig;
    END IF;
    EXECUTE format('REVOKE ALL ON FUNCTION %s FROM PUBLIC', v_sig);
    EXECUTE format('GRANT EXECUTE ON FUNCTION %s TO anon, authenticated', v_sig);
  END LOOP;

  -- 2.3 Verify and grant member-only RPCs (authenticated ONLY; revoke PUBLIC and anon)
  FOREACH v_sig IN ARRAY v_member_rpcs LOOP
    IF to_regprocedure(v_sig) IS NULL THEN
      RAISE EXCEPTION 'دالة RPC للأعضاء غير موجودة أو توقيعها غير مطابق: %', v_sig;
    END IF;
    EXECUTE format('REVOKE ALL ON FUNCTION %s FROM PUBLIC, anon', v_sig);
    EXECUTE format('GRANT EXECUTE ON FUNCTION %s TO authenticated', v_sig);
  END LOOP;

  -- 2.4 Verify and lock down internal maintenance/trigger functions
  FOREACH v_sig IN ARRAY v_internal_funcs LOOP
    IF to_regprocedure(v_sig) IS NULL THEN
      RAISE EXCEPTION 'دالة داخلية مطلوبة غير موجودة أو توقيعها غير مطابق: %', v_sig;
    END IF;
    EXECUTE format('REVOKE ALL ON FUNCTION %s FROM PUBLIC, anon, authenticated', v_sig);
  END LOOP;
END;
$$;

-- ----------------------------------------------------------------------------
-- 3. Preserve least-privilege table grants (no direct writes on chat tables)
-- ----------------------------------------------------------------------------
REVOKE ALL ON public.public_chat_sessions FROM PUBLIC, anon, authenticated;
REVOKE ALL ON public.chat_storage_cleanup_queue FROM PUBLIC, anon, authenticated;
REVOKE INSERT, UPDATE, DELETE ON public.public_chat_messages FROM PUBLIC, anon, authenticated;
REVOKE INSERT, UPDATE, DELETE ON public.private_member_conversations FROM PUBLIC, anon, authenticated;
REVOKE INSERT, UPDATE, DELETE ON public.private_member_messages FROM PUBLIC, anon, authenticated;
REVOKE INSERT, UPDATE, DELETE ON public.public_chat_member_settings FROM PUBLIC, anon, authenticated;
REVOKE INSERT, UPDATE, DELETE ON public.private_chat_requests FROM PUBLIC, anon, authenticated;
REVOKE INSERT, UPDATE, DELETE ON public.chat_notifications FROM PUBLIC, anon, authenticated;

GRANT SELECT ON public.public_chat_messages TO anon, authenticated;
GRANT SELECT ON public.private_member_conversations TO authenticated;
GRANT SELECT ON public.private_member_messages TO authenticated;
GRANT SELECT ON public.public_chat_member_settings TO authenticated;
GRANT SELECT ON public.private_chat_requests TO authenticated;
GRANT SELECT ON public.chat_notifications TO authenticated;

-- ----------------------------------------------------------------------------
-- 4. Reload PostgREST schema cache
-- ----------------------------------------------------------------------------
NOTIFY pgrst, 'reload schema';
