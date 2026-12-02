-- ============================================================================
-- Taaruf Public Live Group Chat & Independent Member-to-Member Private Chat
-- Idempotent migration: safe to re-run without affecting existing tables
-- (ads, favorites, chat_messages, chat_blocks, app_design_settings remain untouched).
-- ============================================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- ----------------------------------------------------------------------------
-- 1. Helper functions: Firebase JWT UID extraction & input validation
-- ----------------------------------------------------------------------------

CREATE OR REPLACE FUNCTION public.firebase_request_uid()
RETURNS TEXT
LANGUAGE SQL
STABLE
AS $$
  SELECT COALESCE(
    NULLIF(auth.jwt() ->> 'sub', ''),
    NULLIF(auth.jwt() ->> 'user_id', '')
  );
$$;

CREATE OR REPLACE FUNCTION public.normalize_chat_nickname(raw_name TEXT)
RETURNS TEXT
LANGUAGE SQL
IMMUTABLE
AS $$
  SELECT lower(regexp_replace(trim(COALESCE(raw_name, '')), '\s+', ' ', 'g'));
$$;

CREATE OR REPLACE FUNCTION public.validate_public_chat_nickname(raw_name TEXT)
RETURNS TEXT
LANGUAGE plpgsql
IMMUTABLE
AS $$
DECLARE
  cleaned TEXT;
  norm TEXT;
BEGIN
  cleaned := regexp_replace(trim(COALESCE(raw_name, '')), '\s+', ' ', 'g');
  IF char_length(cleaned) < 2 OR char_length(cleaned) > 24 THEN
    RAISE EXCEPTION 'يجب أن يكون الاسم المستعار بين حرفين و24 حرفاً.';
  END IF;

  IF cleaned ~ '[\x00-\x1F\x7F]' THEN
    RAISE EXCEPTION 'الاسم المستعار يحتوي على رموز غير مسموح بها.';
  END IF;

  IF cleaned ~* '(https?://|www\.|@|[0-9]{7,})' THEN
    RAISE EXCEPTION 'يُمنع وضع روابط أو بريد إلكتروني أو أرقام هواتف في الاسم.';
  END IF;

  norm := lower(cleaned);
  IF norm IN (
    'admin', 'administrator', 'moderator', 'mod', 'support', 'system', 'official', 'staff', 'owner', 'taaruf',
    'أدمن', 'ادمن', 'الأدمن', 'الادمن', 'الإدارة', 'الادارة', 'مشرف', 'المشرف', 'مدير', 'المدير', 'الدعم', 'الدعم الفني', 'النظام', 'تعارف'
  ) OR EXISTS (
    SELECT 1
    FROM unnest(string_to_array(norm, ' ')) AS token
    WHERE token IN (
      'admin', 'administrator', 'moderator', 'mod', 'support', 'system', 'official', 'staff', 'owner', 'taaruf',
      'أدمن', 'ادمن', 'الأدمن', 'الادمن', 'الإدارة', 'الادارة', 'مشرف', 'المشرف', 'مدير', 'المدير', 'الدعم', 'النظام', 'تعارف'
    )
  ) THEN
    RAISE EXCEPTION 'هذا الاسم محجوز ولا يمكن استخدامه.';
  END IF;

  RETURN cleaned;
END;
$$;

CREATE OR REPLACE FUNCTION public.validate_chat_message_body(raw_body TEXT, max_len INT DEFAULT 500)
RETURNS TEXT
LANGUAGE plpgsql
IMMUTABLE
AS $$
DECLARE
  cleaned TEXT;
BEGIN
  cleaned := trim(regexp_replace(COALESCE(raw_body, ''), '[\x00-\x08\x0B\x0C\x0E-\x1F\x7F]', '', 'g'));
  IF char_length(cleaned) = 0 THEN
    RAISE EXCEPTION 'لا يمكن إرسال رسالة فارغة.';
  END IF;
  IF char_length(cleaned) > max_len THEN
    RAISE EXCEPTION 'الرسالة طويلة جداً (الحد الأقصى % حرفاً).', max_len;
  END IF;
  RETURN cleaned;
END;
$$;

-- ----------------------------------------------------------------------------
-- 2. Independent tables
-- ----------------------------------------------------------------------------

-- 2.1 Guest sessions (server-verified via SHA-256 token hash; no direct client table access)
CREATE TABLE IF NOT EXISTS public.public_chat_sessions (
  session_id UUID PRIMARY KEY,
  token_hash TEXT NOT NULL,
  nickname TEXT NOT NULL,
  normalized_nickname TEXT NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  last_seen_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT public_chat_sessions_nickname_len CHECK (char_length(nickname) BETWEEN 2 AND 24)
);

CREATE INDEX IF NOT EXISTS idx_public_chat_sessions_norm_nick
  ON public.public_chat_sessions (normalized_nickname, last_seen_at DESC);

CREATE INDEX IF NOT EXISTS idx_public_chat_sessions_last_seen
  ON public.public_chat_sessions (last_seen_at DESC);

-- 2.2 Public live group chat messages
CREATE TABLE IF NOT EXISTS public.public_chat_messages (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  sender_type TEXT NOT NULL CHECK (sender_type IN ('guest', 'registered')),
  sender_uid TEXT NULL,
  guest_session_id UUID NULL REFERENCES public.public_chat_sessions(session_id) ON DELETE SET NULL,
  display_name TEXT NOT NULL CHECK (char_length(display_name) BETWEEN 2 AND 40),
  avatar_url TEXT NULL CHECK (avatar_url IS NULL OR avatar_url ~* '^https?://'),
  body TEXT NOT NULL CHECK (char_length(body) BETWEEN 1 AND 500),
  client_nonce TEXT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT public_chat_sender_identity_check CHECK (
    (sender_type = 'guest' AND sender_uid IS NULL AND guest_session_id IS NOT NULL)
    OR
    (sender_type = 'registered' AND sender_uid IS NOT NULL AND guest_session_id IS NULL)
  )
);

CREATE INDEX IF NOT EXISTS idx_public_chat_messages_created_at
  ON public.public_chat_messages (created_at DESC);

CREATE INDEX IF NOT EXISTS idx_public_chat_messages_guest_rate
  ON public.public_chat_messages (guest_session_id, created_at DESC)
  WHERE guest_session_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_public_chat_messages_member_rate
  ON public.public_chat_messages (sender_uid, created_at DESC)
  WHERE sender_uid IS NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS idx_public_chat_messages_client_nonce
  ON public.public_chat_messages (client_nonce)
  WHERE client_nonce IS NOT NULL;

-- 2.3 Independent 1-on-1 member-to-member private conversations (not tied to advertiser cards)
CREATE TABLE IF NOT EXISTS public.private_member_conversations (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  participant_a_uid TEXT NOT NULL,
  participant_b_uid TEXT NOT NULL,
  participant_a_name TEXT NOT NULL DEFAULT 'عضو',
  participant_b_name TEXT NOT NULL DEFAULT 'عضو',
  participant_a_avatar TEXT NULL CHECK (participant_a_avatar IS NULL OR participant_a_avatar ~* '^https?://'),
  participant_b_avatar TEXT NULL CHECK (participant_b_avatar IS NULL OR participant_b_avatar ~* '^https?://'),
  last_message_preview TEXT NOT NULL DEFAULT '',
  last_message_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT private_member_conversations_distinct CHECK (participant_a_uid < participant_b_uid),
  CONSTRAINT private_member_conversations_pair_unique UNIQUE (participant_a_uid, participant_b_uid)
);

CREATE INDEX IF NOT EXISTS idx_private_member_conversations_a
  ON public.private_member_conversations (participant_a_uid, last_message_at DESC);

CREATE INDEX IF NOT EXISTS idx_private_member_conversations_b
  ON public.private_member_conversations (participant_b_uid, last_message_at DESC);

-- 2.4 Independent 1-on-1 member-to-member private messages
CREATE TABLE IF NOT EXISTS public.private_member_messages (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  conversation_id UUID NOT NULL REFERENCES public.private_member_conversations(id) ON DELETE CASCADE,
  sender_uid TEXT NOT NULL,
  recipient_uid TEXT NOT NULL,
  body TEXT NOT NULL CHECK (char_length(body) BETWEEN 1 AND 1000),
  client_nonce TEXT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT private_member_messages_distinct_parties CHECK (sender_uid <> recipient_uid)
);

CREATE INDEX IF NOT EXISTS idx_private_member_messages_conv_created
  ON public.private_member_messages (conversation_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_private_member_messages_sender_rate
  ON public.private_member_messages (sender_uid, created_at DESC);

CREATE UNIQUE INDEX IF NOT EXISTS idx_private_member_messages_client_nonce
  ON public.private_member_messages (conversation_id, client_nonce)
  WHERE client_nonce IS NOT NULL;

-- ----------------------------------------------------------------------------
-- 3. Row Level Security (RLS)
-- ----------------------------------------------------------------------------

ALTER TABLE public.public_chat_sessions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.public_chat_messages ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.private_member_conversations ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.private_member_messages ENABLE ROW LEVEL SECURITY;

-- public_chat_sessions: no direct table policies (accessed strictly via SECURITY DEFINER RPCs)
DROP POLICY IF EXISTS "public_chat_sessions_no_direct_access" ON public.public_chat_sessions;
CREATE POLICY "public_chat_sessions_no_direct_access"
  ON public.public_chat_sessions
  FOR ALL
  TO anon, authenticated
  USING (false)
  WITH CHECK (false);

-- public_chat_messages: readable by visitors and registered users; writes strictly via validated RPCs
DROP POLICY IF EXISTS "public_chat_messages_select_all" ON public.public_chat_messages;
CREATE POLICY "public_chat_messages_select_all"
  ON public.public_chat_messages
  FOR SELECT
  TO anon, authenticated
  USING (true);

DROP POLICY IF EXISTS "public_chat_messages_deny_direct_write" ON public.public_chat_messages;
CREATE POLICY "public_chat_messages_deny_direct_write"
  ON public.public_chat_messages
  FOR INSERT
  TO anon, authenticated
  WITH CHECK (false);

-- private_member_conversations: strictly participants only (Firebase JWT verified); guests denied
DROP POLICY IF EXISTS "private_member_conversations_select_participants" ON public.private_member_conversations;
CREATE POLICY "private_member_conversations_select_participants"
  ON public.private_member_conversations
  FOR SELECT
  TO authenticated
  USING (
    public.firebase_request_uid() IS NOT NULL
    AND public.firebase_request_uid() IN (participant_a_uid, participant_b_uid)
  );

-- private_member_messages: strictly participants of the conversation (Firebase JWT verified); guests denied
DROP POLICY IF EXISTS "private_member_messages_select_participants" ON public.private_member_messages;
CREATE POLICY "private_member_messages_select_participants"
  ON public.private_member_messages
  FOR SELECT
  TO authenticated
  USING (
    public.firebase_request_uid() IS NOT NULL
    AND public.firebase_request_uid() IN (sender_uid, recipient_uid)
    AND EXISTS (
      SELECT 1
      FROM public.private_member_conversations c
      WHERE c.id = private_member_messages.conversation_id
        AND public.firebase_request_uid() IN (c.participant_a_uid, c.participant_b_uid)
    )
  );

-- ----------------------------------------------------------------------------
-- 4. Server-validated RPCs (Guest sessions, Public Chat, Private Member Chat)
-- ----------------------------------------------------------------------------

-- 4.1 Register or update guest session with server-side token hashing & nickname uniqueness
CREATE OR REPLACE FUNCTION public.upsert_public_chat_guest_session(
  p_session_id UUID,
  p_session_token TEXT,
  p_nickname TEXT
)
RETURNS TABLE (
  session_id UUID,
  nickname TEXT,
  created_at TIMESTAMPTZ
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
  v_clean_nick TEXT;
  v_norm_nick TEXT;
  v_token_hash TEXT;
  v_existing RECORD;
BEGIN
  IF p_session_id IS NULL THEN
    RAISE EXCEPTION 'معرّف جلسة الضيف مطلوب.';
  END IF;

  IF length(trim(COALESCE(p_session_token, ''))) < 24 THEN
    RAISE EXCEPTION 'رمز جلسة الضيف غير صالح.';
  END IF;

  v_clean_nick := public.validate_public_chat_nickname(p_nickname);
  v_norm_nick := public.normalize_chat_nickname(v_clean_nick);
  v_token_hash := encode(digest(p_session_token, 'sha256'), 'hex');

  -- Prevent impersonating a recently active registered member name (last 24h)
  IF EXISTS (
    SELECT 1
    FROM public.public_chat_messages m
    WHERE m.sender_type = 'registered'
      AND public.normalize_chat_nickname(m.display_name) = v_norm_nick
      AND m.created_at > now() - interval '24 hours'
  ) THEN
    RAISE EXCEPTION 'هذا الاسم مستخدم حالياً من عضو مسجل، يرجى اختيار اسم آخر.';
  END IF;

  -- Prevent colliding with another active guest session (last 2 hours)
  IF EXISTS (
    SELECT 1
    FROM public.public_chat_sessions s
    WHERE s.normalized_nickname = v_norm_nick
      AND s.session_id <> p_session_id
      AND s.last_seen_at > now() - interval '2 hours'
  ) THEN
    RAISE EXCEPTION 'هذا الاسم مستخدم حالياً في الدردشة، يرجى اختيار اسم مختلف.';
  END IF;

  SELECT s.session_id, s.token_hash, s.created_at
  INTO v_existing
  FROM public.public_chat_sessions s
  WHERE s.session_id = p_session_id;

  IF FOUND THEN
    IF v_existing.token_hash <> v_token_hash THEN
      RAISE EXCEPTION 'جلسة الضيف غير متطابقة، يرجى المحاولة مجدداً.';
    END IF;

    UPDATE public.public_chat_sessions
    SET nickname = v_clean_nick,
        normalized_nickname = v_norm_nick,
        last_seen_at = now()
    WHERE public_chat_sessions.session_id = p_session_id;

    RETURN QUERY
    SELECT p_session_id, v_clean_nick, v_existing.created_at;
  ELSE
    INSERT INTO public.public_chat_sessions (session_id, token_hash, nickname, normalized_nickname)
    VALUES (p_session_id, v_token_hash, v_clean_nick, v_norm_nick);

    RETURN QUERY
    SELECT p_session_id, v_clean_nick, now();
  END IF;
END;
$$;

-- 4.2 Send public message as verified guest session (rate-limited + anti-spam + idempotent nonce)
CREATE OR REPLACE FUNCTION public.send_public_chat_message_guest(
  p_session_id UUID,
  p_session_token TEXT,
  p_nickname TEXT,
  p_body TEXT,
  p_client_nonce TEXT DEFAULT NULL
)
RETURNS SETOF public.public_chat_messages
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
  v_clean_body TEXT;
  v_token_hash TEXT;
  v_session RECORD;
  v_recent_count INT;
  v_last_msg RECORD;
  v_inserted public.public_chat_messages;
BEGIN
  IF p_session_id IS NULL OR length(trim(COALESCE(p_session_token, ''))) < 24 THEN
    RAISE EXCEPTION 'جلسة الضيف غير صالحة.';
  END IF;

  v_clean_body := public.validate_chat_message_body(p_body, 500);
  v_token_hash := encode(digest(p_session_token, 'sha256'), 'hex');

  SELECT * INTO v_session
  FROM public.public_chat_sessions
  WHERE session_id = p_session_id AND token_hash = v_token_hash;

  IF NOT FOUND THEN
    -- Auto-bootstrap if valid fresh session + valid nickname
    PERFORM * FROM public.upsert_public_chat_guest_session(p_session_id, p_session_token, p_nickname);
    SELECT * INTO v_session
    FROM public.public_chat_sessions
    WHERE session_id = p_session_id AND token_hash = v_token_hash;
  END IF;

  -- Idempotency check on reconnect retries
  IF NULLIF(trim(COALESCE(p_client_nonce, '')), '') IS NOT NULL THEN
    SELECT * INTO v_inserted
    FROM public.public_chat_messages
    WHERE client_nonce = trim(p_client_nonce)
      AND guest_session_id = p_session_id
    LIMIT 1;
    IF FOUND THEN
      RETURN NEXT v_inserted;
      RETURN;
    END IF;
  END IF;

  -- Rate limiting: max 12 messages per 60 seconds, min 1.5s interval, no rapid exact duplicate
  SELECT count(*) INTO v_recent_count
  FROM public.public_chat_messages
  WHERE guest_session_id = p_session_id
    AND created_at > now() - interval '60 seconds';

  IF v_recent_count >= 12 THEN
    RAISE EXCEPTION 'أرسلت عدة رسائل بسرعة، يرجى الانتظار قليلاً قبل الإرسال مجدداً.';
  END IF;

  SELECT body, created_at INTO v_last_msg
  FROM public.public_chat_messages
  WHERE guest_session_id = p_session_id
  ORDER BY created_at DESC
  LIMIT 1;

  IF FOUND THEN
    IF v_last_msg.created_at > now() - interval '1500 milliseconds' THEN
      RAISE EXCEPTION 'يرجى الانتظار لحظة بين كل رسالة وأخرى.';
    END IF;
    IF lower(trim(v_last_msg.body)) = lower(v_clean_body)
       AND v_last_msg.created_at > now() - interval '20 seconds' THEN
      RAISE EXCEPTION 'يُمنع تكرار نفس الرسالة بشكل متتابع.';
    END IF;
  END IF;

  UPDATE public.public_chat_sessions
  SET last_seen_at = now()
  WHERE session_id = p_session_id;

  INSERT INTO public.public_chat_messages (
    sender_type,
    sender_uid,
    guest_session_id,
    display_name,
    avatar_url,
    body,
    client_nonce
  )
  VALUES (
    'guest',
    NULL,
    p_session_id,
    v_session.nickname,
    NULL,
    v_clean_body,
    NULLIF(trim(COALESCE(p_client_nonce, '')), '')
  )
  RETURNING * INTO v_inserted;

  RETURN NEXT v_inserted;
END;
$$;

-- 4.3 Send public message as registered Firebase member (UID strictly extracted from JWT)
CREATE OR REPLACE FUNCTION public.send_public_chat_message_member(
  p_display_name TEXT,
  p_avatar_url TEXT DEFAULT NULL,
  p_body TEXT DEFAULT '',
  p_client_nonce TEXT DEFAULT NULL
)
RETURNS SETOF public.public_chat_messages
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
  v_uid TEXT;
  v_clean_name TEXT;
  v_clean_body TEXT;
  v_clean_avatar TEXT;
  v_recent_count INT;
  v_last_msg RECORD;
  v_inserted public.public_chat_messages;
BEGIN
  v_uid := public.firebase_request_uid();
  IF v_uid IS NULL OR length(v_uid) = 0 THEN
    RAISE EXCEPTION 'يرجى تسجيل الدخول بحسابك لإرسال رسالة كعضو مسجل.';
  END IF;

  v_clean_name := public.validate_public_chat_nickname(p_display_name);
  v_clean_body := public.validate_chat_message_body(p_body, 500);
  v_clean_avatar := NULLIF(trim(COALESCE(p_avatar_url, '')), '');
  IF v_clean_avatar IS NOT NULL AND v_clean_avatar !~* '^https?://' THEN
    v_clean_avatar := NULL;
  END IF;

  -- Idempotency check on reconnect retries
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

  -- Rate limiting: max 20 messages per 60 seconds, min 1s interval, no rapid exact duplicate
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
    body,
    client_nonce
  )
  VALUES (
    'registered',
    v_uid,
    NULL,
    v_clean_name,
    v_clean_avatar,
    v_clean_body,
    NULLIF(trim(COALESCE(p_client_nonce, '')), '')
  )
  RETURNING * INTO v_inserted;

  RETURN NEXT v_inserted;
END;
$$;

-- 4.4 Get or create 1-on-1 member private conversation (strictly authenticated via Firebase JWT)
CREATE OR REPLACE FUNCTION public.get_or_create_private_member_conversation(
  p_partner_uid TEXT,
  p_my_name TEXT DEFAULT 'عضو',
  p_my_avatar TEXT DEFAULT NULL,
  p_partner_name TEXT DEFAULT 'عضو',
  p_partner_avatar TEXT DEFAULT NULL
)
RETURNS SETOF public.private_member_conversations
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
  v_uid TEXT;
  v_partner TEXT;
  v_a_uid TEXT;
  v_b_uid TEXT;
  v_a_name TEXT;
  v_b_name TEXT;
  v_a_avatar TEXT;
  v_b_avatar TEXT;
  v_conv public.private_member_conversations;
BEGIN
  v_uid := public.firebase_request_uid();
  IF v_uid IS NULL OR length(v_uid) = 0 THEN
    RAISE EXCEPTION 'للدردشة الخاصة مع الأعضاء، يرجى تسجيل الدخول أو إنشاء حساب أولاً.';
  END IF;

  v_partner := trim(COALESCE(p_partner_uid, ''));
  IF length(v_partner) = 0 THEN
    RAISE EXCEPTION 'معرّف العضو غير صالح.';
  END IF;
  IF v_partner = v_uid THEN
    RAISE EXCEPTION 'لا يمكنك فتح محادثة خاصة مع نفسك.';
  END IF;

  IF v_uid < v_partner THEN
    v_a_uid := v_uid;
    v_b_uid := v_partner;
    v_a_name := COALESCE(NULLIF(trim(p_my_name), ''), 'عضو');
    v_b_name := COALESCE(NULLIF(trim(p_partner_name), ''), 'عضو');
    v_a_avatar := NULLIF(trim(COALESCE(p_my_avatar, '')), '');
    v_b_avatar := NULLIF(trim(COALESCE(p_partner_avatar, '')), '');
  ELSE
    v_a_uid := v_partner;
    v_b_uid := v_uid;
    v_a_name := COALESCE(NULLIF(trim(p_partner_name), ''), 'عضو');
    v_b_name := COALESCE(NULLIF(trim(p_my_name), ''), 'عضو');
    v_a_avatar := NULLIF(trim(COALESCE(p_partner_avatar, '')), '');
    v_b_avatar := NULLIF(trim(COALESCE(p_my_avatar, '')), '');
  END IF;

  IF v_a_avatar IS NOT NULL AND v_a_avatar !~* '^https?://' THEN v_a_avatar := NULL; END IF;
  IF v_b_avatar IS NOT NULL AND v_b_avatar !~* '^https?://' THEN v_b_avatar := NULL; END IF;

  INSERT INTO public.private_member_conversations (
    participant_a_uid,
    participant_b_uid,
    participant_a_name,
    participant_b_name,
    participant_a_avatar,
    participant_b_avatar
  )
  VALUES (v_a_uid, v_b_uid, v_a_name, v_b_name, v_a_avatar, v_b_avatar)
  ON CONFLICT (participant_a_uid, participant_b_uid)
  DO UPDATE SET
    participant_a_name = COALESCE(NULLIF(EXCLUDED.participant_a_name, 'عضو'), private_member_conversations.participant_a_name),
    participant_b_name = COALESCE(NULLIF(EXCLUDED.participant_b_name, 'عضو'), private_member_conversations.participant_b_name),
    participant_a_avatar = COALESCE(EXCLUDED.participant_a_avatar, private_member_conversations.participant_a_avatar),
    participant_b_avatar = COALESCE(EXCLUDED.participant_b_avatar, private_member_conversations.participant_b_avatar)
  RETURNING * INTO v_conv;

  RETURN NEXT v_conv;
END;
$$;

-- 4.5 Send 1-on-1 private message between two registered members (strictly participant-verified)
CREATE OR REPLACE FUNCTION public.send_private_member_message(
  p_conversation_id UUID,
  p_body TEXT,
  p_client_nonce TEXT DEFAULT NULL
)
RETURNS SETOF public.private_member_messages
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
  v_uid TEXT;
  v_clean_body TEXT;
  v_conv public.private_member_conversations;
  v_recipient TEXT;
  v_recent_count INT;
  v_inserted public.private_member_messages;
BEGIN
  v_uid := public.firebase_request_uid();
  IF v_uid IS NULL OR length(v_uid) = 0 THEN
    RAISE EXCEPTION 'للدردشة الخاصة مع الأعضاء، يرجى تسجيل الدخول أو إنشاء حساب أولاً.';
  END IF;

  IF p_conversation_id IS NULL THEN
    RAISE EXCEPTION 'معرّف المحادثة غير صالح.';
  END IF;

  v_clean_body := public.validate_chat_message_body(p_body, 1000);

  SELECT * INTO v_conv
  FROM public.private_member_conversations
  WHERE id = p_conversation_id;

  IF NOT FOUND THEN
    RAISE EXCEPTION 'المحادثة غير موجودة.';
  END IF;

  IF v_uid <> v_conv.participant_a_uid AND v_uid <> v_conv.participant_b_uid THEN
    RAISE EXCEPTION 'ليس لديك صلاحية الوصول إلى هذه المحادثة الخاصة.';
  END IF;

  v_recipient := CASE WHEN v_uid = v_conv.participant_a_uid THEN v_conv.participant_b_uid ELSE v_conv.participant_a_uid END;

  -- Idempotency check on reconnect retries
  IF NULLIF(trim(COALESCE(p_client_nonce, '')), '') IS NOT NULL THEN
    SELECT * INTO v_inserted
    FROM public.private_member_messages
    WHERE conversation_id = p_conversation_id
      AND client_nonce = trim(p_client_nonce)
      AND sender_uid = v_uid
    LIMIT 1;
    IF FOUND THEN
      RETURN NEXT v_inserted;
      RETURN;
    END IF;
  END IF;

  SELECT count(*) INTO v_recent_count
  FROM public.private_member_messages
  WHERE sender_uid = v_uid
    AND created_at > now() - interval '60 seconds';

  IF v_recent_count >= 30 THEN
    RAISE EXCEPTION 'أرسلت عدة رسائل بسرعة، يرجى الانتظار قليلاً.';
  END IF;

  INSERT INTO public.private_member_messages (
    conversation_id,
    sender_uid,
    recipient_uid,
    body,
    client_nonce
  )
  VALUES (
    p_conversation_id,
    v_uid,
    v_recipient,
    v_clean_body,
    NULLIF(trim(COALESCE(p_client_nonce, '')), '')
  )
  RETURNING * INTO v_inserted;

  UPDATE public.private_member_conversations
  SET last_message_preview = left(v_clean_body, 140),
      last_message_at = v_inserted.created_at
  WHERE id = p_conversation_id;

  RETURN NEXT v_inserted;
END;
$$;

-- ----------------------------------------------------------------------------
-- 5. Grants & Supabase Realtime Publication
-- ----------------------------------------------------------------------------

GRANT SELECT ON public.public_chat_messages TO anon, authenticated;
GRANT SELECT ON public.private_member_conversations TO authenticated;
GRANT SELECT ON public.private_member_messages TO authenticated;

REVOKE ALL ON public.public_chat_sessions FROM anon, authenticated;
REVOKE INSERT, UPDATE, DELETE ON public.public_chat_messages FROM anon, authenticated;
REVOKE INSERT, UPDATE, DELETE ON public.private_member_conversations FROM anon, authenticated;
REVOKE INSERT, UPDATE, DELETE ON public.private_member_messages FROM anon, authenticated;

GRANT EXECUTE ON FUNCTION public.upsert_public_chat_guest_session(UUID, TEXT, TEXT) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.send_public_chat_message_guest(UUID, TEXT, TEXT, TEXT, TEXT) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.send_public_chat_message_member(TEXT, TEXT, TEXT, TEXT) TO authenticated;
GRANT EXECUTE ON FUNCTION public.get_or_create_private_member_conversation(TEXT, TEXT, TEXT, TEXT, TEXT) TO authenticated;
GRANT EXECUTE ON FUNCTION public.send_private_member_message(UUID, TEXT, TEXT) TO authenticated;

DO $$
BEGIN
  IF EXISTS (SELECT 1 FROM pg_publication WHERE pubname = 'supabase_realtime') THEN
    IF NOT EXISTS (
      SELECT 1 FROM pg_publication_tables
      WHERE pubname = 'supabase_realtime' AND schemaname = 'public' AND tablename = 'public_chat_messages'
    ) THEN
      ALTER PUBLICATION supabase_realtime ADD TABLE public.public_chat_messages;
    END IF;

    IF NOT EXISTS (
      SELECT 1 FROM pg_publication_tables
      WHERE pubname = 'supabase_realtime' AND schemaname = 'public' AND tablename = 'private_member_messages'
    ) THEN
      ALTER PUBLICATION supabase_realtime ADD TABLE public.private_member_messages;
    END IF;
  END IF;
END;
$$;
