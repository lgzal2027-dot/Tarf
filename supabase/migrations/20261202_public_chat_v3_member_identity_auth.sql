-- ============================================================================
-- Taaruf Public Live Group Chat v3 — Member Identity Settings & Firebase Auth Hardening
-- Independent, idempotent migration (safe to re-run; preserves all existing tables,
-- data, guest flows, retention triggers, and RLS policies).
--
-- IMPORTANT SUPABASE DASHBOARD PREREQUISITE FOR FIREBASE AUTH:
--   Authentication -> Third-Party Auth -> Add Provider -> Firebase
--   Firebase Project ID: nudity-and-beauty
-- This enables PostgREST & Realtime to verify Firebase RS256 ID Tokens natively,
-- map verified sessions to role `authenticated`, and expose `sub`/`user_id` claims.
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 1. Add persistent chat display_name column to public_chat_member_settings
-- ----------------------------------------------------------------------------

ALTER TABLE public.public_chat_member_settings
  ADD COLUMN IF NOT EXISTS display_name TEXT NULL;

DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1
    FROM pg_constraint
    WHERE conname = 'public_chat_member_settings_display_name_len'
      AND conrelid = 'public.public_chat_member_settings'::regclass
  ) THEN
    ALTER TABLE public.public_chat_member_settings
      ADD CONSTRAINT public_chat_member_settings_display_name_len
      CHECK (
        display_name IS NULL
        OR (char_length(trim(display_name)) BETWEEN 2 AND 24)
      );
  END IF;
END;
$$;

-- ----------------------------------------------------------------------------
-- 2. Harden public.firebase_request_uid() (strictly server-verified JWT only)
--    Never trusts client payload; reads exclusively from PostgREST verified JWT
--    claims (`auth.jwt()` / `request.jwt.claim.*` / `request.jwt.claims`).
--    Returns NULL for unauthenticated requests or Supabase anon keys (no sub).
-- ----------------------------------------------------------------------------

CREATE OR REPLACE FUNCTION public.firebase_request_uid()
RETURNS TEXT
LANGUAGE plpgsql
STABLE
SET search_path = public, auth, extensions
AS $$
DECLARE
  v_claims JSONB;
  v_uid TEXT;
BEGIN
  BEGIN
    v_claims := auth.jwt();
  EXCEPTION WHEN OTHERS THEN
    v_claims := NULL;
  END;

  IF v_claims IS NOT NULL THEN
    v_uid := COALESCE(
      NULLIF(trim(COALESCE(v_claims ->> 'sub', '')), ''),
      NULLIF(trim(COALESCE(v_claims ->> 'user_id', '')), '')
    );
    IF v_uid IS NOT NULL THEN
      RETURN v_uid;
    END IF;
  END IF;

  v_uid := COALESCE(
    NULLIF(trim(COALESCE(current_setting('request.jwt.claim.sub', true), '')), ''),
    NULLIF(trim(COALESCE(current_setting('request.jwt.claim.user_id', true), '')), '')
  );
  IF v_uid IS NOT NULL THEN
    RETURN v_uid;
  END IF;

  BEGIN
    v_claims := NULLIF(current_setting('request.jwt.claims', true), '')::jsonb;
  EXCEPTION WHEN OTHERS THEN
    v_claims := NULL;
  END;

  IF v_claims IS NOT NULL THEN
    v_uid := COALESCE(
      NULLIF(trim(COALESCE(v_claims ->> 'sub', '')), ''),
      NULLIF(trim(COALESCE(v_claims ->> 'user_id', '')), '')
    );
    IF v_uid IS NOT NULL THEN
      RETURN v_uid;
    END IF;
  END IF;

  RETURN NULL;
END;
$$;

-- ----------------------------------------------------------------------------
-- 3. Unified Member Chat Settings RPC (atomic display_name + color_key + avatar)
--    Strictly owner-only via verified Firebase JWT UID; never mutates other users.
-- ----------------------------------------------------------------------------

CREATE OR REPLACE FUNCTION public.upsert_member_chat_settings_v2(
  p_display_name TEXT DEFAULT NULL,
  p_color_key TEXT DEFAULT NULL,
  p_avatar_url TEXT DEFAULT NULL
)
RETURNS SETOF public.public_chat_member_settings
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, auth, extensions
AS $$
DECLARE
  v_uid TEXT;
  v_clean_name TEXT;
  v_color TEXT;
  v_avatar TEXT;
  v_row public.public_chat_member_settings;
BEGIN
  v_uid := public.firebase_request_uid();
  IF v_uid IS NULL OR length(v_uid) = 0 THEN
    RAISE EXCEPTION 'يرجى تسجيل الدخول بحسابك لحفظ إعدادات الدردشة.';
  END IF;

  v_avatar := public.validate_safe_avatar_url(p_avatar_url);

  IF p_display_name IS NOT NULL AND trim(p_display_name) <> '' THEN
    v_clean_name := public.validate_public_chat_nickname(p_display_name);
  ELSE
    v_clean_name := NULL;
  END IF;

  IF p_color_key IS NOT NULL AND trim(p_color_key) <> '' THEN
    v_color := public.validate_chat_color_key(p_color_key);
  ELSE
    v_color := NULL;
  END IF;

  SELECT * INTO v_row
  FROM public.public_chat_member_settings
  WHERE user_uid = v_uid;

  IF NOT FOUND THEN
    INSERT INTO public.public_chat_member_settings (
      user_uid,
      display_name,
      color_key,
      avatar_url,
      updated_at
    )
    VALUES (
      v_uid,
      v_clean_name,
      COALESCE(v_color, 'cyan'),
      v_avatar,
      now()
    )
    RETURNING * INTO v_row;
  ELSE
    IF v_clean_name IS NOT NULL
       OR v_color IS NOT NULL
       OR (v_avatar IS NOT NULL AND v_row.avatar_url IS DISTINCT FROM v_avatar) THEN
      UPDATE public.public_chat_member_settings
      SET display_name = COALESCE(v_clean_name, public_chat_member_settings.display_name),
          color_key = COALESCE(v_color, public_chat_member_settings.color_key),
          avatar_url = COALESCE(v_avatar, public_chat_member_settings.avatar_url),
          updated_at = now()
      WHERE user_uid = v_uid
      RETURNING * INTO v_row;
    END IF;
  END IF;

  -- Synchronize updated display_name / color_key / avatar into member conversations & pending requests
  IF v_clean_name IS NOT NULL OR v_color IS NOT NULL OR v_avatar IS NOT NULL THEN
    UPDATE public.private_member_conversations
    SET participant_a_name = CASE
          WHEN participant_a_uid = v_uid AND v_row.display_name IS NOT NULL THEN v_row.display_name
          ELSE participant_a_name
        END,
        participant_b_name = CASE
          WHEN participant_b_uid = v_uid AND v_row.display_name IS NOT NULL THEN v_row.display_name
          ELSE participant_b_name
        END,
        participant_a_color = CASE
          WHEN participant_a_uid = v_uid THEN v_row.color_key
          ELSE participant_a_color
        END,
        participant_b_color = CASE
          WHEN participant_b_uid = v_uid THEN v_row.color_key
          ELSE participant_b_color
        END,
        participant_a_avatar = CASE
          WHEN participant_a_uid = v_uid AND v_row.avatar_url IS NOT NULL THEN v_row.avatar_url
          ELSE participant_a_avatar
        END,
        participant_b_avatar = CASE
          WHEN participant_b_uid = v_uid AND v_row.avatar_url IS NOT NULL THEN v_row.avatar_url
          ELSE participant_b_avatar
        END
    WHERE participant_a_uid = v_uid OR participant_b_uid = v_uid;

    UPDATE public.private_chat_requests
    SET sender_name = CASE
          WHEN sender_uid = v_uid AND v_row.display_name IS NOT NULL THEN v_row.display_name
          ELSE sender_name
        END,
        recipient_name = CASE
          WHEN recipient_uid = v_uid AND v_row.display_name IS NOT NULL THEN v_row.display_name
          ELSE recipient_name
        END,
        sender_color_key = CASE
          WHEN sender_uid = v_uid THEN v_row.color_key
          ELSE sender_color_key
        END,
        recipient_color_key = CASE
          WHEN recipient_uid = v_uid THEN v_row.color_key
          ELSE recipient_color_key
        END
    WHERE status = 'PENDING'
      AND (sender_uid = v_uid OR recipient_uid = v_uid);
  END IF;

  RETURN NEXT v_row;
END;
$$;

-- Keep legacy 2-parameter RPC backward-compatible while preserving display_name
CREATE OR REPLACE FUNCTION public.get_or_upsert_member_chat_settings(
  p_color_key TEXT DEFAULT NULL,
  p_avatar_url TEXT DEFAULT NULL
)
RETURNS SETOF public.public_chat_member_settings
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, auth, extensions
AS $$
BEGIN
  RETURN QUERY
  SELECT *
  FROM public.upsert_member_chat_settings_v2(
    p_display_name := NULL,
    p_color_key := p_color_key,
    p_avatar_url := p_avatar_url
  );
END;
$$;

-- ----------------------------------------------------------------------------
-- 4. Update send_public_chat_message_member_v2 to use authoritative saved
--    display_name & color_key from public_chat_member_settings and hardened
--    JWT UID resolution.
-- ----------------------------------------------------------------------------

CREATE OR REPLACE FUNCTION public.send_public_chat_message_member_v2(
  p_display_name TEXT,
  p_avatar_url TEXT DEFAULT NULL,
  p_body TEXT DEFAULT '',
  p_client_nonce TEXT DEFAULT NULL
)
RETURNS SETOF public.public_chat_messages
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, auth, extensions
AS $$
DECLARE
  v_uid TEXT;
  v_saved_name TEXT;
  v_clean_name TEXT;
  v_clean_body TEXT;
  v_clean_avatar TEXT;
  v_color_key TEXT;
  v_recent_count INT;
  v_last_msg RECORD;
  v_inserted public.public_chat_messages;
BEGIN
  v_uid := public.firebase_request_uid();
  IF v_uid IS NULL OR length(v_uid) = 0 THEN
    RAISE EXCEPTION 'يرجى تسجيل الدخول بحسابك لإرسال رسالة كعضو مسجل.';
  END IF;

  v_clean_body := public.validate_chat_message_body(p_body, 500);
  v_clean_avatar := public.validate_safe_avatar_url(p_avatar_url);

  SELECT
    NULLIF(trim(COALESCE(s.display_name, '')), ''),
    COALESCE(s.color_key, 'cyan'),
    COALESCE(v_clean_avatar, s.avatar_url)
  INTO v_saved_name, v_color_key, v_clean_avatar
  FROM public.public_chat_member_settings s
  WHERE s.user_uid = v_uid;

  IF v_saved_name IS NOT NULL THEN
    v_clean_name := public.validate_public_chat_nickname(v_saved_name);
  ELSE
    v_clean_name := public.validate_public_chat_nickname(p_display_name);
  END IF;

  IF v_color_key IS NULL THEN
    v_color_key := 'cyan';
  END IF;

  -- Idempotency check
  IF NULLIF(trim(COALESCE(p_client_nonce, '')), '') IS NOT NULL THEN
    SELECT * INTO v_inserted
    FROM public.public_chat_messages
    WHERE client_nonce = trim(p_client_nonce)
      AND sender_uid = v_uid
    LIMIT 1;
    IF FOUND THEN
      RETURN NEXT v_inserted;
      RETURN;
    END IF;
  END IF;

  SELECT count(*) INTO v_recent_count
  FROM public.public_chat_messages
  WHERE sender_uid = v_uid
    AND created_at > now() - interval '60 seconds';

  IF v_recent_count >= 20 THEN
    RAISE EXCEPTION 'أرسلت عدة رسائل بسرعة، يرجى الانتظار قليلاً قبل الإرسال مجدداً.';
  END IF;

  SELECT body, created_at INTO v_last_msg
  FROM public.public_chat_messages
  WHERE sender_uid = v_uid
  ORDER BY created_at DESC
  LIMIT 1;

  IF FOUND THEN
    IF v_last_msg.created_at > now() - interval '1000 milliseconds' THEN
      RAISE EXCEPTION 'يرجى الانتظار لحظة بين كل رسالة وأخرى.';
    END IF;
    IF lower(trim(v_last_msg.body)) = lower(v_clean_body)
       AND v_last_msg.created_at > now() - interval '15 seconds' THEN
      RAISE EXCEPTION 'يُمنع تكرار نفس الرسالة بشكل متتابع.';
    END IF;
  END IF;

  INSERT INTO public.public_chat_messages (
    sender_type,
    sender_uid,
    guest_session_id,
    display_name,
    avatar_url,
    color_key,
    body,
    client_nonce
  )
  VALUES (
    'registered',
    v_uid,
    NULL,
    v_clean_name,
    v_clean_avatar,
    public.validate_chat_color_key(v_color_key),
    v_clean_body,
    NULLIF(trim(COALESCE(p_client_nonce, '')), '')
  )
  RETURNING * INTO v_inserted;

  RETURN NEXT v_inserted;
END;
$$;

-- ----------------------------------------------------------------------------
-- 5. Strict Least-Privilege RLS & Function Grants (member RPCs = authenticated only)
-- ----------------------------------------------------------------------------

ALTER TABLE public.public_chat_member_settings ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "public_chat_member_settings_select_own" ON public.public_chat_member_settings;
CREATE POLICY "public_chat_member_settings_select_own"
  ON public.public_chat_member_settings
  FOR SELECT
  TO authenticated
  USING (user_uid = public.firebase_request_uid());

REVOKE INSERT, UPDATE, DELETE ON public.public_chat_member_settings FROM PUBLIC, anon, authenticated;
GRANT SELECT ON public.public_chat_member_settings TO authenticated;

-- Ensure read-only JWT helper is executable during RLS evaluation
GRANT EXECUTE ON FUNCTION public.firebase_request_uid() TO anon, authenticated;

-- Revoke PUBLIC & anon execute on all v3 member-only RPCs and grant exclusively to authenticated
REVOKE ALL ON FUNCTION public.upsert_member_chat_settings_v2(TEXT, TEXT, TEXT) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.get_or_upsert_member_chat_settings(TEXT, TEXT) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.send_public_chat_message_member_v2(TEXT, TEXT, TEXT, TEXT) FROM PUBLIC, anon;

GRANT EXECUTE ON FUNCTION public.upsert_member_chat_settings_v2(TEXT, TEXT, TEXT) TO authenticated;
GRANT EXECUTE ON FUNCTION public.get_or_upsert_member_chat_settings(TEXT, TEXT) TO authenticated;
GRANT EXECUTE ON FUNCTION public.send_public_chat_message_member_v2(TEXT, TEXT, TEXT, TEXT) TO authenticated;

-- Explicitly enforce REVOKE FROM PUBLIC, anon + GRANT TO authenticated across ALL v1 & v2 member-only RPCs
-- (including private chat messages, private chat requests, read receipts, and inbox) without altering guest RPCs
DO $$
BEGIN
  -- v1 member RPCs (20261130)
  IF to_regprocedure('public.send_public_chat_message_member(text,text,text,text)') IS NOT NULL THEN
    REVOKE ALL ON FUNCTION public.send_public_chat_message_member(TEXT, TEXT, TEXT, TEXT) FROM PUBLIC, anon;
    GRANT EXECUTE ON FUNCTION public.send_public_chat_message_member(TEXT, TEXT, TEXT, TEXT) TO authenticated;
  END IF;

  IF to_regprocedure('public.get_or_create_private_member_conversation(text,text,text,text,text)') IS NOT NULL THEN
    REVOKE ALL ON FUNCTION public.get_or_create_private_member_conversation(TEXT, TEXT, TEXT, TEXT, TEXT) FROM PUBLIC, anon;
    GRANT EXECUTE ON FUNCTION public.get_or_create_private_member_conversation(TEXT, TEXT, TEXT, TEXT, TEXT) TO authenticated;
  END IF;

  IF to_regprocedure('public.send_private_member_message(uuid,text,text)') IS NOT NULL THEN
    REVOKE ALL ON FUNCTION public.send_private_member_message(UUID, TEXT, TEXT) FROM PUBLIC, anon;
    GRANT EXECUTE ON FUNCTION public.send_private_member_message(UUID, TEXT, TEXT) TO authenticated;
  END IF;

  -- v2 private-chat & request member RPCs (20261201)
  IF to_regprocedure('public.create_private_chat_request(text,text,text,text,text)') IS NOT NULL THEN
    REVOKE ALL ON FUNCTION public.create_private_chat_request(TEXT, TEXT, TEXT, TEXT, TEXT) FROM PUBLIC, anon;
    GRANT EXECUTE ON FUNCTION public.create_private_chat_request(TEXT, TEXT, TEXT, TEXT, TEXT) TO authenticated;
  END IF;

  IF to_regprocedure('public.respond_private_chat_request(uuid,boolean)') IS NOT NULL THEN
    REVOKE ALL ON FUNCTION public.respond_private_chat_request(UUID, BOOLEAN) FROM PUBLIC, anon;
    GRANT EXECUTE ON FUNCTION public.respond_private_chat_request(UUID, BOOLEAN) TO authenticated;
  END IF;

  IF to_regprocedure('public.send_private_member_message_v2(uuid,text,text)') IS NOT NULL THEN
    REVOKE ALL ON FUNCTION public.send_private_member_message_v2(UUID, TEXT, TEXT) FROM PUBLIC, anon;
    GRANT EXECUTE ON FUNCTION public.send_private_member_message_v2(UUID, TEXT, TEXT) TO authenticated;
  END IF;

  IF to_regprocedure('public.mark_private_conversation_read(uuid)') IS NOT NULL THEN
    REVOKE ALL ON FUNCTION public.mark_private_conversation_read(UUID) FROM PUBLIC, anon;
    GRANT EXECUTE ON FUNCTION public.mark_private_conversation_read(UUID) TO authenticated;
  END IF;

  IF to_regprocedure('public.get_private_chat_inbox()') IS NOT NULL THEN
    REVOKE ALL ON FUNCTION public.get_private_chat_inbox() FROM PUBLIC, anon;
    GRANT EXECUTE ON FUNCTION public.get_private_chat_inbox() TO authenticated;
  END IF;

  -- Internal maintenance functions remain strictly non-callable by PUBLIC, anon, authenticated
  IF to_regprocedure('public.enqueue_and_purge_temp_chat_storage(text,text)') IS NOT NULL THEN
    REVOKE ALL ON FUNCTION public.enqueue_and_purge_temp_chat_storage(TEXT, TEXT) FROM PUBLIC, anon, authenticated;
  END IF;

  IF to_regprocedure('public.cleanup_expired_guest_chat_sessions()') IS NOT NULL THEN
    REVOKE ALL ON FUNCTION public.cleanup_expired_guest_chat_sessions() FROM PUBLIC, anon, authenticated;
  END IF;
END;
$$;

