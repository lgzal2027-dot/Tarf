-- ============================================================================
-- Taaruf Public Chat v2: Colors, Guest Avatars, Private Chat Requests,
-- Inbox Read Tracking, Realtime Notifications, and Strict 40-Message Retention
--
-- Independent, idempotent migration (safe to re-run).
-- Does NOT modify older migration files or unrelated tables
-- (ads, favorites, chat_messages, chat_blocks, app_design_settings remain untouched).
-- ============================================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- ----------------------------------------------------------------------------
-- 1. Strict Color Palette Validation & Helper Functions
-- ----------------------------------------------------------------------------

CREATE OR REPLACE FUNCTION public.validate_chat_color_key(raw_color TEXT)
RETURNS TEXT
LANGUAGE plpgsql
IMMUTABLE
AS $$
DECLARE
  cleaned TEXT;
BEGIN
  cleaned := lower(trim(COALESCE(raw_color, '')));
  IF cleaned = '' THEN
    RETURN 'cyan';
  END IF;
  IF cleaned NOT IN (
    'purple',
    'blue',
    'green',
    'pink',
    'orange',
    'red',
    'cyan',
    'gold',
    'indigo',
    'teal'
  ) THEN
    RAISE EXCEPTION 'اللون المختار غير مسموح به، يرجى الاختيار من لوحة الألوان المعتمدة.';
  END IF;
  RETURN cleaned;
END;
$$;

CREATE OR REPLACE FUNCTION public.validate_safe_avatar_url(raw_url TEXT)
RETURNS TEXT
LANGUAGE plpgsql
IMMUTABLE
AS $$
DECLARE
  cleaned TEXT;
BEGIN
  cleaned := NULLIF(trim(COALESCE(raw_url, '')), '');
  IF cleaned IS NULL THEN
    RETURN NULL;
  END IF;
  IF cleaned !~* '^https?://\S+$' OR length(cleaned) > 1024 THEN
    RAISE EXCEPTION 'رابط الصورة الرمزية غير صالح.';
  END IF;
  RETURN cleaned;
END;
$$;

-- ----------------------------------------------------------------------------
-- 2. Non-destructive Column Additions on Existing Public/Private Chat Tables
-- ----------------------------------------------------------------------------

ALTER TABLE public.public_chat_sessions
  ADD COLUMN IF NOT EXISTS avatar_url TEXT NULL,
  ADD COLUMN IF NOT EXISTS avatar_storage_path TEXT NULL,
  ADD COLUMN IF NOT EXISTS color_key TEXT NOT NULL DEFAULT 'cyan';

ALTER TABLE public.public_chat_messages
  ADD COLUMN IF NOT EXISTS color_key TEXT NOT NULL DEFAULT 'cyan',
  ADD COLUMN IF NOT EXISTS attachment_storage_path TEXT NULL;

ALTER TABLE public.private_member_conversations
  ADD COLUMN IF NOT EXISTS participant_a_color TEXT NOT NULL DEFAULT 'cyan',
  ADD COLUMN IF NOT EXISTS participant_b_color TEXT NOT NULL DEFAULT 'cyan',
  ADD COLUMN IF NOT EXISTS participant_a_last_read_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  ADD COLUMN IF NOT EXISTS participant_b_last_read_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  ADD COLUMN IF NOT EXISTS approved_request_id UUID NULL;

ALTER TABLE public.private_member_messages
  ADD COLUMN IF NOT EXISTS sender_color_key TEXT NOT NULL DEFAULT 'cyan',
  ADD COLUMN IF NOT EXISTS is_read BOOLEAN NOT NULL DEFAULT false,
  ADD COLUMN IF NOT EXISTS read_at TIMESTAMPTZ NULL,
  ADD COLUMN IF NOT EXISTS attachment_storage_path TEXT NULL;

-- Backfill existing legacy conversations as authorized so existing members never lose access
UPDATE public.private_member_conversations
SET participant_a_color = COALESCE(NULLIF(participant_a_color, ''), 'cyan'),
    participant_b_color = COALESCE(NULLIF(participant_b_color, ''), 'cyan')
WHERE participant_a_color IS NULL OR participant_b_color IS NULL;

-- ----------------------------------------------------------------------------
-- 3. New Tables: Member Chat Settings, Private Requests, Notifications, Cleanup Queue
-- ----------------------------------------------------------------------------

-- 3.1 Registered member persistent chat preferences (saved color & avatar)
CREATE TABLE IF NOT EXISTS public.public_chat_member_settings (
  user_uid TEXT PRIMARY KEY,
  color_key TEXT NOT NULL DEFAULT 'cyan'
    CHECK (color_key IN ('purple','blue','green','pink','orange','red','cyan','gold','indigo','teal')),
  avatar_url TEXT NULL CHECK (avatar_url IS NULL OR avatar_url ~* '^https?://'),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 3.2 Private chat permission requests (strict PENDING -> ACCEPTED / REJECTED lifecycle)
CREATE TABLE IF NOT EXISTS public.private_chat_requests (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  sender_uid TEXT NOT NULL,
  recipient_uid TEXT NOT NULL,
  sender_name TEXT NOT NULL DEFAULT 'عضو',
  sender_avatar TEXT NULL CHECK (sender_avatar IS NULL OR sender_avatar ~* '^https?://'),
  sender_color_key TEXT NOT NULL DEFAULT 'cyan'
    CHECK (sender_color_key IN ('purple','blue','green','pink','orange','red','cyan','gold','indigo','teal')),
  recipient_name TEXT NOT NULL DEFAULT 'عضو',
  recipient_avatar TEXT NULL CHECK (recipient_avatar IS NULL OR recipient_avatar ~* '^https?://'),
  recipient_color_key TEXT NOT NULL DEFAULT 'cyan'
    CHECK (recipient_color_key IN ('purple','blue','green','pink','orange','red','cyan','gold','indigo','teal')),
  status TEXT NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'ACCEPTED', 'REJECTED')),
  conversation_id UUID NULL REFERENCES public.private_member_conversations(id) ON DELETE SET NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  responded_at TIMESTAMPTZ NULL,
  CONSTRAINT private_chat_requests_distinct_users CHECK (sender_uid <> recipient_uid)
);

-- Prevent duplicate PENDING requests between the same pair in either direction
CREATE UNIQUE INDEX IF NOT EXISTS idx_private_chat_requests_unique_pending_pair
  ON public.private_chat_requests (
    LEAST(sender_uid, recipient_uid),
    GREATEST(sender_uid, recipient_uid)
  )
  WHERE status = 'PENDING';

CREATE INDEX IF NOT EXISTS idx_private_chat_requests_recipient
  ON public.private_chat_requests (recipient_uid, status, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_private_chat_requests_sender
  ON public.private_chat_requests (sender_uid, status, created_at DESC);

-- 3.3 Real-time private chat notifications (strictly recipient-only)
CREATE TABLE IF NOT EXISTS public.chat_notifications (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  recipient_uid TEXT NOT NULL,
  actor_uid TEXT NOT NULL,
  actor_name TEXT NOT NULL DEFAULT 'عضو',
  kind TEXT NOT NULL CHECK (kind IN ('PRIVATE_REQUEST', 'REQUEST_ACCEPTED', 'REQUEST_REJECTED', 'PRIVATE_MESSAGE')),
  title TEXT NOT NULL,
  body TEXT NOT NULL,
  request_id UUID NULL REFERENCES public.private_chat_requests(id) ON DELETE CASCADE,
  conversation_id UUID NULL REFERENCES public.private_member_conversations(id) ON DELETE CASCADE,
  is_read BOOLEAN NOT NULL DEFAULT false,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_chat_notifications_recipient
  ON public.chat_notifications (recipient_uid, is_read, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_private_member_messages_unread
  ON public.private_member_messages (conversation_id, recipient_uid, is_read)
  WHERE is_read = false;

-- 3.4 Storage cleanup audit queue (strictly temporary guest/message attachments; never permanent profiles)
CREATE TABLE IF NOT EXISTS public.chat_storage_cleanup_queue (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  bucket_id TEXT NOT NULL DEFAULT 'public-assets',
  storage_path TEXT NOT NULL,
  reason TEXT NOT NULL,
  queued_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  deleted_at TIMESTAMPTZ NULL
);

-- ----------------------------------------------------------------------------
-- 4. Row Level Security (RLS) — Server-Enforced Privacy via Firebase JWT
-- ----------------------------------------------------------------------------

ALTER TABLE public.public_chat_member_settings ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.private_chat_requests ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.chat_notifications ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.chat_storage_cleanup_queue ENABLE ROW LEVEL SECURITY;

-- public_chat_member_settings: owner-only read; writes via RPC
DROP POLICY IF EXISTS "member_chat_settings_select_own" ON public.public_chat_member_settings;
CREATE POLICY "member_chat_settings_select_own"
  ON public.public_chat_member_settings
  FOR SELECT
  TO authenticated
  USING (
    public.firebase_request_uid() IS NOT NULL
    AND public.firebase_request_uid() = user_uid
  );

DROP POLICY IF EXISTS "member_chat_settings_deny_direct_write" ON public.public_chat_member_settings;
CREATE POLICY "member_chat_settings_deny_direct_write"
  ON public.public_chat_member_settings
  FOR INSERT
  TO anon, authenticated
  WITH CHECK (false);

-- private_chat_requests: strictly sender or recipient (authenticated only; guests & third parties denied)
DROP POLICY IF EXISTS "private_chat_requests_select_parties" ON public.private_chat_requests;
CREATE POLICY "private_chat_requests_select_parties"
  ON public.private_chat_requests
  FOR SELECT
  TO authenticated
  USING (
    public.firebase_request_uid() IS NOT NULL
    AND public.firebase_request_uid() IN (sender_uid, recipient_uid)
  );

DROP POLICY IF EXISTS "private_chat_requests_deny_direct_write" ON public.private_chat_requests;
CREATE POLICY "private_chat_requests_deny_direct_write"
  ON public.private_chat_requests
  FOR INSERT
  TO anon, authenticated
  WITH CHECK (false);

-- chat_notifications: strictly recipient only (guests & third parties denied)
DROP POLICY IF EXISTS "chat_notifications_select_recipient" ON public.chat_notifications;
CREATE POLICY "chat_notifications_select_recipient"
  ON public.chat_notifications
  FOR SELECT
  TO authenticated
  USING (
    public.firebase_request_uid() IS NOT NULL
    AND public.firebase_request_uid() = recipient_uid
  );

DROP POLICY IF EXISTS "chat_notifications_deny_direct_write" ON public.chat_notifications;
CREATE POLICY "chat_notifications_deny_direct_write"
  ON public.chat_notifications
  FOR INSERT
  TO anon, authenticated
  WITH CHECK (false);

-- chat_storage_cleanup_queue: no direct client access
DROP POLICY IF EXISTS "chat_storage_cleanup_no_direct_access" ON public.chat_storage_cleanup_queue;
CREATE POLICY "chat_storage_cleanup_no_direct_access"
  ON public.chat_storage_cleanup_queue
  FOR ALL
  TO anon, authenticated
  USING (false)
  WITH CHECK (false);

-- ----------------------------------------------------------------------------
-- 5. Storage Temp Cleanup Helper & Strict 40-Message Retention Triggers
-- ----------------------------------------------------------------------------

-- Safely deletes temporary storage objects ONLY under chat-guests/ or chat-temp/ prefixes.
-- NEVER deletes permanent user avatars or advertiser card photos.
CREATE OR REPLACE FUNCTION public.enqueue_and_purge_temp_chat_storage(
  p_storage_path TEXT,
  p_reason TEXT
)
RETURNS VOID
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, storage, extensions
AS $$
DECLARE
  v_clean TEXT;
  v_deleted BOOLEAN := false;
BEGIN
  v_clean := ltrim(trim(COALESCE(p_storage_path, '')), '/');
  IF v_clean = '' THEN
    RETURN;
  END IF;

  -- Strict prefix guard: never touch permanent user or ad photos
  IF NOT (v_clean LIKE 'chat-guests/%' OR v_clean LIKE 'chat-temp/%') THEN
    RETURN;
  END IF;

  BEGIN
    DELETE FROM storage.objects
    WHERE bucket_id = 'public-assets'
      AND name = v_clean;
    v_deleted := true;
  EXCEPTION WHEN OTHERS THEN
    v_deleted := false;
  END;

  INSERT INTO public.chat_storage_cleanup_queue (bucket_id, storage_path, reason, deleted_at)
  VALUES ('public-assets', v_clean, p_reason, CASE WHEN v_deleted THEN now() ELSE NULL END);
END;
$$;

-- Clean up expired guest sessions (> 6 hours inactive) and their temporary avatars
CREATE OR REPLACE FUNCTION public.cleanup_expired_guest_chat_sessions()
RETURNS INT
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, storage, extensions
AS $$
DECLARE
  v_rec RECORD;
  v_count INT := 0;
BEGIN
  FOR v_rec IN
    SELECT session_id, avatar_storage_path
    FROM public.public_chat_sessions
    WHERE last_seen_at < now() - interval '6 hours'
    LIMIT 100
  LOOP
    IF v_rec.avatar_storage_path IS NOT NULL THEN
      PERFORM public.enqueue_and_purge_temp_chat_storage(
        v_rec.avatar_storage_path,
        'expired_guest_session'
      );
    END IF;
    DELETE FROM public.public_chat_sessions WHERE session_id = v_rec.session_id;
    v_count := v_count + 1;
  END LOOP;
  RETURN v_count;
END;
$$;

-- Trigger 5.1: Enforce strictly max 40 messages in public_chat_messages (room-wide)
CREATE OR REPLACE FUNCTION public.enforce_public_chat_40_message_limit()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, storage, extensions
AS $$
DECLARE
  v_rec RECORD;
BEGIN
  PERFORM pg_advisory_xact_lock(hashtext('public_chat_messages_retention_40'));

  FOR v_rec IN
    DELETE FROM public.public_chat_messages
    WHERE id IN (
      SELECT id
      FROM public.public_chat_messages
      ORDER BY created_at DESC, id DESC
      OFFSET 40
    )
    RETURNING attachment_storage_path
  LOOP
    IF v_rec.attachment_storage_path IS NOT NULL THEN
      PERFORM public.enqueue_and_purge_temp_chat_storage(
        v_rec.attachment_storage_path,
        'public_chat_40_retention'
      );
    END IF;
  END LOOP;

  RETURN NULL;
END;
$$;

DROP TRIGGER IF EXISTS trg_enforce_public_chat_40_limit ON public.public_chat_messages;
CREATE TRIGGER trg_enforce_public_chat_40_limit
  AFTER INSERT ON public.public_chat_messages
  FOR EACH STATEMENT
  EXECUTE FUNCTION public.enforce_public_chat_40_message_limit();

-- Trigger 5.2: Enforce strictly max 40 messages per private conversation independently
CREATE OR REPLACE FUNCTION public.enforce_private_chat_40_message_limit()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, storage, extensions
AS $$
DECLARE
  v_rec RECORD;
BEGIN
  PERFORM pg_advisory_xact_lock(hashtext('private_chat_retention_40_' || NEW.conversation_id::text));

  FOR v_rec IN
    DELETE FROM public.private_member_messages
    WHERE id IN (
      SELECT id
      FROM public.private_member_messages
      WHERE conversation_id = NEW.conversation_id
      ORDER BY created_at DESC, id DESC
      OFFSET 40
    )
    RETURNING attachment_storage_path
  LOOP
    IF v_rec.attachment_storage_path IS NOT NULL THEN
      PERFORM public.enqueue_and_purge_temp_chat_storage(
        v_rec.attachment_storage_path,
        'private_chat_40_retention'
      );
    END IF;
  END LOOP;

  RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_enforce_private_chat_40_limit ON public.private_member_messages;
CREATE TRIGGER trg_enforce_private_chat_40_limit
  AFTER INSERT ON public.private_member_messages
  FOR EACH ROW
  EXECUTE FUNCTION public.enforce_private_chat_40_message_limit();

-- ----------------------------------------------------------------------------
-- 6. Hardened v2 RPCs (JWT-Verified, Safe search_path, Strict Authorization)
-- ----------------------------------------------------------------------------

-- 6.1 Guest session registration v2 (requires nickname + avatar + approved color)
CREATE OR REPLACE FUNCTION public.upsert_public_chat_guest_session_v2(
  p_session_id UUID,
  p_session_token TEXT,
  p_nickname TEXT,
  p_avatar_url TEXT,
  p_avatar_storage_path TEXT DEFAULT NULL,
  p_color_key TEXT DEFAULT 'cyan'
)
RETURNS TABLE (
  session_id UUID,
  nickname TEXT,
  avatar_url TEXT,
  color_key TEXT,
  created_at TIMESTAMPTZ
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, storage, extensions
AS $$
DECLARE
  v_clean_nick TEXT;
  v_norm_nick TEXT;
  v_clean_avatar TEXT;
  v_clean_path TEXT;
  v_clean_color TEXT;
  v_token_hash TEXT;
  v_existing RECORD;
BEGIN
  IF p_session_id IS NULL THEN
    RAISE EXCEPTION 'معرّف جلسة الزائر مطلوب.';
  END IF;

  IF length(trim(COALESCE(p_session_token, ''))) < 24 THEN
    RAISE EXCEPTION 'رمز جلسة الزائر غير صالح.';
  END IF;

  v_clean_nick := public.validate_public_chat_nickname(p_nickname);
  v_norm_nick := public.normalize_chat_nickname(v_clean_nick);
  v_clean_avatar := public.validate_safe_avatar_url(p_avatar_url);
  IF v_clean_avatar IS NULL THEN
    RAISE EXCEPTION 'يرجى اختيار صورة رمزية من الهاتف قبل الدخول كزائر.';
  END IF;

  v_clean_path := NULLIF(ltrim(trim(COALESCE(p_avatar_storage_path, '')), '/'), '');
  IF v_clean_path IS NOT NULL AND NOT (v_clean_path LIKE 'chat-guests/%') THEN
    RAISE EXCEPTION 'مسار صورة جلسة الزائر غير مسموح به.';
  END IF;

  v_clean_color := public.validate_chat_color_key(p_color_key);
  v_token_hash := encode(digest(p_session_token, 'sha256'), 'hex');

  -- Opportunistic cleanup of expired guest sessions (>6h)
  PERFORM public.cleanup_expired_guest_chat_sessions();

  -- Prevent impersonating a recently active registered member name
  IF EXISTS (
    SELECT 1
    FROM public.public_chat_messages m
    WHERE m.sender_type = 'registered'
      AND public.normalize_chat_nickname(m.display_name) = v_norm_nick
      AND m.created_at > now() - interval '24 hours'
  ) THEN
    RAISE EXCEPTION 'هذا الاسم مستخدم حالياً من عضو مسجل، يرجى اختيار اسم آخر.';
  END IF;

  -- Prevent colliding with another active guest session
  IF EXISTS (
    SELECT 1
    FROM public.public_chat_sessions s
    WHERE s.normalized_nickname = v_norm_nick
      AND s.session_id <> p_session_id
      AND s.last_seen_at > now() - interval '2 hours'
  ) THEN
    RAISE EXCEPTION 'هذا الاسم مستخدم حالياً في الدردشة، يرجى اختيار اسم مختلف.';
  END IF;

  SELECT s.session_id, s.token_hash, s.created_at, s.avatar_storage_path
  INTO v_existing
  FROM public.public_chat_sessions s
  WHERE s.session_id = p_session_id;

  IF FOUND THEN
    IF v_existing.token_hash <> v_token_hash THEN
      RAISE EXCEPTION 'جلسة الزائر غير متطابقة، يرجى بدء جلسة جديدة.';
    END IF;

    UPDATE public.public_chat_sessions
    SET nickname = v_clean_nick,
        normalized_nickname = v_norm_nick,
        avatar_url = v_clean_avatar,
        avatar_storage_path = COALESCE(v_clean_path, public_chat_sessions.avatar_storage_path),
        color_key = v_clean_color,
        last_seen_at = now()
    WHERE public_chat_sessions.session_id = p_session_id;

    RETURN QUERY
    SELECT p_session_id, v_clean_nick, v_clean_avatar, v_clean_color, v_existing.created_at;
  ELSE
    INSERT INTO public.public_chat_sessions (
      session_id, token_hash, nickname, normalized_nickname, avatar_url, avatar_storage_path, color_key
    )
    VALUES (
      p_session_id, v_token_hash, v_clean_nick, v_norm_nick, v_clean_avatar, v_clean_path, v_clean_color
    );

    RETURN QUERY
    SELECT p_session_id, v_clean_nick, v_clean_avatar, v_clean_color, now();
  END IF;
END;
$$;

-- 6.2 Send public message as verified guest (strictly uses server-stored nickname, avatar, color_key)
CREATE OR REPLACE FUNCTION public.send_public_chat_message_guest_v2(
  p_session_id UUID,
  p_session_token TEXT,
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
  v_session public.public_chat_sessions;
  v_recent_count INT;
  v_last_msg RECORD;
  v_inserted public.public_chat_messages;
BEGIN
  IF p_session_id IS NULL OR length(trim(COALESCE(p_session_token, ''))) < 24 THEN
    RAISE EXCEPTION 'جلسة الزائر غير صالحة.';
  END IF;

  v_clean_body := public.validate_chat_message_body(p_body, 500);
  v_token_hash := encode(digest(p_session_token, 'sha256'), 'hex');

  SELECT * INTO v_session
  FROM public.public_chat_sessions
  WHERE session_id = p_session_id
    AND token_hash = v_token_hash;

  IF NOT FOUND THEN
    RAISE EXCEPTION 'انتهت صلاحية جلسة الزائر، يرجى إعادة الدخول بالاسم والصورة واللون.';
  END IF;

  -- Idempotency check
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

  -- Rate limiting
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
    color_key,
    body,
    client_nonce
  )
  VALUES (
    'guest',
    NULL,
    p_session_id,
    v_session.nickname,
    v_session.avatar_url,
    public.validate_chat_color_key(v_session.color_key),
    v_clean_body,
    NULLIF(trim(COALESCE(p_client_nonce, '')), '')
  )
  RETURNING * INTO v_inserted;

  RETURN NEXT v_inserted;
END;
$$;

-- 6.3 Get or update registered member's persistent chat settings (color & avatar)
CREATE OR REPLACE FUNCTION public.get_or_upsert_member_chat_settings(
  p_color_key TEXT DEFAULT NULL,
  p_avatar_url TEXT DEFAULT NULL
)
RETURNS SETOF public.public_chat_member_settings
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
  v_uid TEXT;
  v_color TEXT;
  v_avatar TEXT;
  v_row public.public_chat_member_settings;
BEGIN
  v_uid := public.firebase_request_uid();
  IF v_uid IS NULL OR length(v_uid) = 0 THEN
    RAISE EXCEPTION 'يرجى تسجيل الدخول بحسابك لحفظ إعدادات الدردشة.';
  END IF;

  v_avatar := public.validate_safe_avatar_url(p_avatar_url);

  IF p_color_key IS NOT NULL AND trim(p_color_key) <> '' THEN
    v_color := public.validate_chat_color_key(p_color_key);
    INSERT INTO public.public_chat_member_settings (user_uid, color_key, avatar_url, updated_at)
    VALUES (v_uid, v_color, v_avatar, now())
    ON CONFLICT (user_uid) DO UPDATE
      SET color_key = v_color,
          avatar_url = COALESCE(v_avatar, public_chat_member_settings.avatar_url),
          updated_at = now()
    RETURNING * INTO v_row;

    -- Keep conversation partner color metadata fresh
    UPDATE public.private_member_conversations
    SET participant_a_color = CASE WHEN participant_a_uid = v_uid THEN v_color ELSE participant_a_color END,
        participant_b_color = CASE WHEN participant_b_uid = v_uid THEN v_color ELSE participant_b_color END
    WHERE participant_a_uid = v_uid OR participant_b_uid = v_uid;
  ELSE
    SELECT * INTO v_row
    FROM public.public_chat_member_settings
    WHERE user_uid = v_uid;

    IF NOT FOUND THEN
      INSERT INTO public.public_chat_member_settings (user_uid, color_key, avatar_url, updated_at)
      VALUES (v_uid, 'cyan', v_avatar, now())
      RETURNING * INTO v_row;
    ELSIF v_avatar IS NOT NULL AND v_row.avatar_url IS DISTINCT FROM v_avatar THEN
      UPDATE public.public_chat_member_settings
      SET avatar_url = v_avatar, updated_at = now()
      WHERE user_uid = v_uid
      RETURNING * INTO v_row;
    END IF;
  END IF;

  RETURN NEXT v_row;
END;
$$;

-- 6.4 Send public message as registered member v2 (locks color_key from server settings)
CREATE OR REPLACE FUNCTION public.send_public_chat_message_member_v2(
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
  v_color_key TEXT;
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
  v_clean_avatar := public.validate_safe_avatar_url(p_avatar_url);

  SELECT COALESCE(s.color_key, 'cyan'), COALESCE(v_clean_avatar, s.avatar_url)
  INTO v_color_key, v_clean_avatar
  FROM public.public_chat_member_settings s
  WHERE s.user_uid = v_uid;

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

-- 6.5 Create private chat request (registered -> registered only; prevents duplicate PENDING)
CREATE OR REPLACE FUNCTION public.create_private_chat_request(
  p_recipient_uid TEXT,
  p_sender_name TEXT DEFAULT 'عضو',
  p_sender_avatar TEXT DEFAULT NULL,
  p_recipient_name TEXT DEFAULT 'عضو',
  p_recipient_avatar TEXT DEFAULT NULL
)
RETURNS SETOF public.private_chat_requests
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
  v_uid TEXT;
  v_recipient TEXT;
  v_sender_name TEXT;
  v_recipient_name TEXT;
  v_sender_avatar TEXT;
  v_recipient_avatar TEXT;
  v_sender_color TEXT;
  v_recipient_color TEXT;
  v_existing_conv public.private_member_conversations;
  v_existing_req public.private_chat_requests;
  v_created public.private_chat_requests;
  v_low TEXT;
  v_high TEXT;
BEGIN
  v_uid := public.firebase_request_uid();
  IF v_uid IS NULL OR length(v_uid) = 0 THEN
    RAISE EXCEPTION 'لطلب مراسلة خاصة، يرجى تسجيل الدخول أو إنشاء حساب في تطبيق تعارف أولاً.';
  END IF;

  v_recipient := trim(COALESCE(p_recipient_uid, ''));
  IF length(v_recipient) = 0 THEN
    RAISE EXCEPTION 'معرّف العضو المطلوب مراسلته غير صالح.';
  END IF;
  IF v_recipient = v_uid THEN
    RAISE EXCEPTION 'لا يمكنك إرسال طلب مراسلة خاصة إلى نفسك.';
  END IF;

  v_sender_name := COALESCE(NULLIF(trim(p_sender_name), ''), 'عضو');
  v_recipient_name := COALESCE(NULLIF(trim(p_recipient_name), ''), 'عضو');
  v_sender_avatar := public.validate_safe_avatar_url(p_sender_avatar);
  v_recipient_avatar := public.validate_safe_avatar_url(p_recipient_avatar);

  SELECT COALESCE(color_key, 'cyan') INTO v_sender_color
  FROM public.public_chat_member_settings WHERE user_uid = v_uid;
  v_sender_color := COALESCE(v_sender_color, 'cyan');

  SELECT COALESCE(color_key, 'cyan') INTO v_recipient_color
  FROM public.public_chat_member_settings WHERE user_uid = v_recipient;
  v_recipient_color := COALESCE(v_recipient_color, 'cyan');

  v_low := LEAST(v_uid, v_recipient);
  v_high := GREATEST(v_uid, v_recipient);

  -- Check if an authorized conversation already exists between these two members
  SELECT * INTO v_existing_conv
  FROM public.private_member_conversations
  WHERE participant_a_uid = v_low AND participant_b_uid = v_high
  LIMIT 1;

  IF FOUND THEN
    SELECT * INTO v_existing_req
    FROM public.private_chat_requests
    WHERE conversation_id = v_existing_conv.id AND status = 'ACCEPTED'
    ORDER BY created_at DESC
    LIMIT 1;
    IF FOUND THEN
      RETURN NEXT v_existing_req;
      RETURN;
    END IF;
  END IF;

  -- Prevent duplicate pending request in either direction
  SELECT * INTO v_existing_req
  FROM public.private_chat_requests
  WHERE LEAST(sender_uid, recipient_uid) = v_low
    AND GREATEST(sender_uid, recipient_uid) = v_high
    AND status = 'PENDING'
  LIMIT 1;

  IF FOUND THEN
    IF v_existing_req.sender_uid = v_uid THEN
      RAISE EXCEPTION 'لديك طلب مراسلة معلق بالفعل مع هذا العضو في انتظار موافقته.';
    ELSE
      RAISE EXCEPTION 'هذا العضو أرسل لك طلب مراسلة بالفعل — يمكنك قبوله من صندوق الرسائل الخاصة.';
    END IF;
  END IF;

  INSERT INTO public.private_chat_requests (
    sender_uid,
    recipient_uid,
    sender_name,
    sender_avatar,
    sender_color_key,
    recipient_name,
    recipient_avatar,
    recipient_color_key,
    status
  )
  VALUES (
    v_uid,
    v_recipient,
    v_sender_name,
    v_sender_avatar,
    v_sender_color,
    v_recipient_name,
    v_recipient_avatar,
    v_recipient_color,
    'PENDING'
  )
  RETURNING * INTO v_created;

  INSERT INTO public.chat_notifications (
    recipient_uid,
    actor_uid,
    actor_name,
    kind,
    title,
    body,
    request_id
  )
  VALUES (
    v_recipient,
    v_uid,
    v_sender_name,
    'PRIVATE_REQUEST',
    'طلب مراسلة خاصة',
    'لديك طلب مراسلة خاصة من ' || v_sender_name || '.',
    v_created.id
  );

  RETURN NEXT v_created;
END;
$$;

-- 6.6 Respond to private chat request (ONLY original recipient; ONLY while PENDING)
CREATE OR REPLACE FUNCTION public.respond_private_chat_request(
  p_request_id UUID,
  p_accept BOOLEAN
)
RETURNS SETOF public.private_chat_requests
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
  v_uid TEXT;
  v_req public.private_chat_requests;
  v_updated public.private_chat_requests;
  v_conv public.private_member_conversations;
  v_a_uid TEXT;
  v_b_uid TEXT;
  v_a_name TEXT;
  v_b_name TEXT;
  v_a_avatar TEXT;
  v_b_avatar TEXT;
  v_a_color TEXT;
  v_b_color TEXT;
BEGIN
  v_uid := public.firebase_request_uid();
  IF v_uid IS NULL OR length(v_uid) = 0 THEN
    RAISE EXCEPTION 'يرجى تسجيل الدخول للرد على طلبات المراسلة.';
  END IF;

  IF p_request_id IS NULL THEN
    RAISE EXCEPTION 'معرّف طلب المراسلة غير صالح.';
  END IF;

  SELECT * INTO v_req
  FROM public.private_chat_requests
  WHERE id = p_request_id
  FOR UPDATE;

  IF NOT FOUND THEN
    RAISE EXCEPTION 'طلب المراسلة غير موجود.';
  END IF;

  IF v_req.recipient_uid <> v_uid THEN
    RAISE EXCEPTION 'غير مصرح: لا يمكن قبول أو رفض الطلب إلا من قِبل المستقبل الأصلي فقط.';
  END IF;

  IF v_req.status <> 'PENDING' THEN
    RAISE EXCEPTION 'تم حسم هذا الطلب مسبقاً ولا يمكن تعديل حالته.';
  END IF;

  -- Mark pending request notification as read for recipient
  UPDATE public.chat_notifications
  SET is_read = true
  WHERE request_id = v_req.id AND recipient_uid = v_uid;

  IF p_accept THEN
    IF v_req.sender_uid < v_req.recipient_uid THEN
      v_a_uid := v_req.sender_uid;
      v_b_uid := v_req.recipient_uid;
      v_a_name := v_req.sender_name;
      v_b_name := v_req.recipient_name;
      v_a_avatar := v_req.sender_avatar;
      v_b_avatar := v_req.recipient_avatar;
      v_a_color := v_req.sender_color_key;
      v_b_color := v_req.recipient_color_key;
    ELSE
      v_a_uid := v_req.recipient_uid;
      v_b_uid := v_req.sender_uid;
      v_a_name := v_req.recipient_name;
      v_b_name := v_req.sender_name;
      v_a_avatar := v_req.recipient_avatar;
      v_b_avatar := v_req.sender_avatar;
      v_a_color := v_req.recipient_color_key;
      v_b_color := v_req.sender_color_key;
    END IF;

    INSERT INTO public.private_member_conversations (
      participant_a_uid,
      participant_b_uid,
      participant_a_name,
      participant_b_name,
      participant_a_avatar,
      participant_b_avatar,
      participant_a_color,
      participant_b_color,
      approved_request_id
    )
    VALUES (
      v_a_uid, v_b_uid, v_a_name, v_b_name, v_a_avatar, v_b_avatar, v_a_color, v_b_color, v_req.id
    )
    ON CONFLICT (participant_a_uid, participant_b_uid)
    DO UPDATE SET
      participant_a_name = COALESCE(NULLIF(EXCLUDED.participant_a_name, 'عضو'), private_member_conversations.participant_a_name),
      participant_b_name = COALESCE(NULLIF(EXCLUDED.participant_b_name, 'عضو'), private_member_conversations.participant_b_name),
      participant_a_avatar = COALESCE(EXCLUDED.participant_a_avatar, private_member_conversations.participant_a_avatar),
      participant_b_avatar = COALESCE(EXCLUDED.participant_b_avatar, private_member_conversations.participant_b_avatar),
      participant_a_color = EXCLUDED.participant_a_color,
      participant_b_color = EXCLUDED.participant_b_color,
      approved_request_id = v_req.id
    RETURNING * INTO v_conv;

    UPDATE public.private_chat_requests
    SET status = 'ACCEPTED',
        conversation_id = v_conv.id,
        responded_at = now()
    WHERE id = v_req.id
    RETURNING * INTO v_updated;

    INSERT INTO public.chat_notifications (
      recipient_uid,
      actor_uid,
      actor_name,
      kind,
      title,
      body,
      request_id,
      conversation_id
    )
    VALUES (
      v_req.sender_uid,
      v_uid,
      v_req.recipient_name,
      'REQUEST_ACCEPTED',
      'تم قبول طلب المراسلة',
      'وافق ' || v_req.recipient_name || ' على طلب المراسلة الخاصة.',
      v_req.id,
      v_conv.id
    );
  ELSE
    UPDATE public.private_chat_requests
    SET status = 'REJECTED',
        conversation_id = NULL,
        responded_at = now()
    WHERE id = v_req.id
    RETURNING * INTO v_updated;

    INSERT INTO public.chat_notifications (
      recipient_uid,
      actor_uid,
      actor_name,
      kind,
      title,
      body,
      request_id
    )
    VALUES (
      v_req.sender_uid,
      v_uid,
      v_req.recipient_name,
      'REQUEST_REJECTED',
      'تم رفض طلب المراسلة',
      'اعتذر ' || v_req.recipient_name || ' عن قبول طلب المراسلة الخاصة.',
      v_req.id
    );
  END IF;

  RETURN NEXT v_updated;
END;
$$;

-- 6.7 Send private message v2 (locks sender color from server settings, sets is_read=false, enforces 40 limit)
CREATE OR REPLACE FUNCTION public.send_private_member_message_v2(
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
  v_sender_color TEXT;
  v_sender_name TEXT;
  v_recent_count INT;
  v_inserted public.private_member_messages;
BEGIN
  v_uid := public.firebase_request_uid();
  IF v_uid IS NULL OR length(v_uid) = 0 THEN
    RAISE EXCEPTION 'للمراسلة الخاصة، يرجى تسجيل الدخول بحسابك أولاً.';
  END IF;

  IF p_conversation_id IS NULL THEN
    RAISE EXCEPTION 'معرّف المحادثة غير صالح.';
  END IF;

  v_clean_body := public.validate_chat_message_body(p_body, 1000);

  SELECT * INTO v_conv
  FROM public.private_member_conversations
  WHERE id = p_conversation_id;

  IF NOT FOUND THEN
    RAISE EXCEPTION 'المحادثة غير موجودة أو غير مصرح بها.';
  END IF;

  IF v_uid <> v_conv.participant_a_uid AND v_uid <> v_conv.participant_b_uid THEN
    RAISE EXCEPTION 'غير مصرح: لا يمكنك إرسال رسائل في محادثة لا تنتمي إليها.';
  END IF;

  v_recipient := CASE WHEN v_uid = v_conv.participant_a_uid THEN v_conv.participant_b_uid ELSE v_conv.participant_a_uid END;
  v_sender_name := CASE WHEN v_uid = v_conv.participant_a_uid THEN v_conv.participant_a_name ELSE v_conv.participant_b_name END;

  SELECT COALESCE(color_key, 'cyan') INTO v_sender_color
  FROM public.public_chat_member_settings
  WHERE user_uid = v_uid;
  v_sender_color := COALESCE(v_sender_color, 'cyan');

  -- Idempotency check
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
    sender_color_key,
    body,
    is_read,
    client_nonce
  )
  VALUES (
    p_conversation_id,
    v_uid,
    v_recipient,
    v_sender_color,
    v_clean_body,
    false,
    NULLIF(trim(COALESCE(p_client_nonce, '')), '')
  )
  RETURNING * INTO v_inserted;

  UPDATE public.private_member_conversations
  SET last_message_preview = left(v_clean_body, 140),
      last_message_at = v_inserted.created_at,
      participant_a_color = CASE WHEN participant_a_uid = v_uid THEN v_sender_color ELSE participant_a_color END,
      participant_b_color = CASE WHEN participant_b_uid = v_uid THEN v_sender_color ELSE participant_b_color END
  WHERE id = p_conversation_id;

  RETURN NEXT v_inserted;
END;
$$;

-- 6.8 Mark private conversation messages as read (server-confirmed read receipt)
CREATE OR REPLACE FUNCTION public.mark_private_conversation_read(
  p_conversation_id UUID
)
RETURNS INT
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
  v_uid TEXT;
  v_conv public.private_member_conversations;
  v_updated_count INT := 0;
BEGIN
  v_uid := public.firebase_request_uid();
  IF v_uid IS NULL OR length(v_uid) = 0 THEN
    RAISE EXCEPTION 'يرجى تسجيل الدخول لتحديث حالة القراءة.';
  END IF;

  SELECT * INTO v_conv
  FROM public.private_member_conversations
  WHERE id = p_conversation_id;

  IF NOT FOUND OR (v_uid <> v_conv.participant_a_uid AND v_uid <> v_conv.participant_b_uid) THEN
    RAISE EXCEPTION 'غير مصرح بتحديث حالة قراءة هذه المحادثة.';
  END IF;

  UPDATE public.private_member_messages
  SET is_read = true,
      read_at = now()
  WHERE conversation_id = p_conversation_id
    AND recipient_uid = v_uid
    AND is_read = false;

  GET DIAGNOSTICS v_updated_count = ROW_COUNT;

  UPDATE public.private_member_conversations
  SET participant_a_last_read_at = CASE WHEN participant_a_uid = v_uid THEN now() ELSE participant_a_last_read_at END,
      participant_b_last_read_at = CASE WHEN participant_b_uid = v_uid THEN now() ELSE participant_b_last_read_at END
  WHERE id = p_conversation_id;

  UPDATE public.chat_notifications
  SET is_read = true
  WHERE conversation_id = p_conversation_id
    AND recipient_uid = v_uid
    AND is_read = false;

  RETURN v_updated_count;
END;
$$;

-- 6.9 Fetch authenticated user's private inbox with accurate server-computed unread counts
CREATE OR REPLACE FUNCTION public.get_private_chat_inbox()
RETURNS TABLE (
  id UUID,
  participant_a_uid TEXT,
  participant_b_uid TEXT,
  participant_a_name TEXT,
  participant_b_name TEXT,
  participant_a_avatar TEXT,
  participant_b_avatar TEXT,
  participant_a_color TEXT,
  participant_b_color TEXT,
  last_message_preview TEXT,
  last_message_at TIMESTAMPTZ,
  unread_count BIGINT
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
  v_uid TEXT;
BEGIN
  v_uid := public.firebase_request_uid();
  IF v_uid IS NULL OR length(v_uid) = 0 THEN
    RAISE EXCEPTION 'يرجى تسجيل الدخول لعرض صندوق الرسائل الخاصة.';
  END IF;

  RETURN QUERY
  SELECT
    c.id,
    c.participant_a_uid,
    c.participant_b_uid,
    c.participant_a_name,
    c.participant_b_name,
    c.participant_a_avatar,
    c.participant_b_avatar,
    c.participant_a_color,
    c.participant_b_color,
    c.last_message_preview,
    c.last_message_at,
    (
      SELECT count(*)
      FROM public.private_member_messages m
      WHERE m.conversation_id = c.id
        AND m.recipient_uid = v_uid
        AND m.is_read = false
    ) AS unread_count
  FROM public.private_member_conversations c
  WHERE v_uid IN (c.participant_a_uid, c.participant_b_uid)
  ORDER BY c.last_message_at DESC;
END;
$$;

-- ----------------------------------------------------------------------------
-- 7. Storage Policy for Temporary Guest Avatars (chat-guests/ prefix ONLY)
-- ----------------------------------------------------------------------------

-- Wrapped in a safe exception block: on hosted Supabase the SQL role running
-- migrations may not own storage.objects ("must be owner of table objects",
-- SQLSTATE 42501). In that case we only emit a NOTICE and continue so that
-- Section 8 (GRANT EXECUTE on RPCs) is ALWAYS executed.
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
        AND (storage.extension(name) IN ('jpg', 'jpeg', 'png', 'webp'))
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
  END IF;
EXCEPTION
  WHEN insufficient_privilege THEN
    RAISE NOTICE 'تخطي سياسات storage.objects لعدم ملكية الجدول - أضفها من لوحة Storage';
END;
$$;

-- ----------------------------------------------------------------------------
-- 8. Explicit Least-Privilege Grants & Realtime Publication Setup
-- ----------------------------------------------------------------------------

GRANT SELECT ON public.public_chat_member_settings TO authenticated;
GRANT SELECT ON public.private_chat_requests TO authenticated;
GRANT SELECT ON public.chat_notifications TO authenticated;

REVOKE ALL ON public.chat_storage_cleanup_queue FROM PUBLIC, anon, authenticated;
REVOKE INSERT, UPDATE, DELETE ON public.public_chat_member_settings FROM PUBLIC, anon, authenticated;
REVOKE INSERT, UPDATE, DELETE ON public.private_chat_requests FROM PUBLIC, anon, authenticated;
REVOKE INSERT, UPDATE, DELETE ON public.chat_notifications FROM PUBLIC, anon, authenticated;

-- Revoke PUBLIC execute on all new SECURITY DEFINER RPCs, then grant explicitly
REVOKE ALL ON FUNCTION public.enqueue_and_purge_temp_chat_storage(TEXT, TEXT) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.cleanup_expired_guest_chat_sessions() FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.upsert_public_chat_guest_session_v2(UUID, TEXT, TEXT, TEXT, TEXT, TEXT) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.send_public_chat_message_guest_v2(UUID, TEXT, TEXT, TEXT) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.get_or_upsert_member_chat_settings(TEXT, TEXT) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.send_public_chat_message_member_v2(TEXT, TEXT, TEXT, TEXT) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.create_private_chat_request(TEXT, TEXT, TEXT, TEXT, TEXT) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.respond_private_chat_request(UUID, BOOLEAN) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.send_private_member_message_v2(UUID, TEXT, TEXT) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.mark_private_conversation_read(UUID) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.get_private_chat_inbox() FROM PUBLIC;

GRANT EXECUTE ON FUNCTION public.upsert_public_chat_guest_session_v2(UUID, TEXT, TEXT, TEXT, TEXT, TEXT) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.send_public_chat_message_guest_v2(UUID, TEXT, TEXT, TEXT) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.get_or_upsert_member_chat_settings(TEXT, TEXT) TO authenticated;
GRANT EXECUTE ON FUNCTION public.send_public_chat_message_member_v2(TEXT, TEXT, TEXT, TEXT) TO authenticated;
GRANT EXECUTE ON FUNCTION public.create_private_chat_request(TEXT, TEXT, TEXT, TEXT, TEXT) TO authenticated;
GRANT EXECUTE ON FUNCTION public.respond_private_chat_request(UUID, BOOLEAN) TO authenticated;
GRANT EXECUTE ON FUNCTION public.send_private_member_message_v2(UUID, TEXT, TEXT) TO authenticated;
GRANT EXECUTE ON FUNCTION public.mark_private_conversation_read(UUID) TO authenticated;
GRANT EXECUTE ON FUNCTION public.get_private_chat_inbox() TO authenticated;

-- Enable REPLICA IDENTITY FULL for Realtime UPDATE events (accept/reject/read status)
ALTER TABLE public.private_chat_requests REPLICA IDENTITY FULL;
ALTER TABLE public.private_member_messages REPLICA IDENTITY FULL;
ALTER TABLE public.private_member_conversations REPLICA IDENTITY FULL;
ALTER TABLE public.chat_notifications REPLICA IDENTITY FULL;

DO $$
BEGIN
  IF EXISTS (SELECT 1 FROM pg_publication WHERE pubname = 'supabase_realtime') THEN
    IF NOT EXISTS (
      SELECT 1 FROM pg_publication_tables
      WHERE pubname = 'supabase_realtime' AND schemaname = 'public' AND tablename = 'private_chat_requests'
    ) THEN
      ALTER PUBLICATION supabase_realtime ADD TABLE public.private_chat_requests;
    END IF;

    IF NOT EXISTS (
      SELECT 1 FROM pg_publication_tables
      WHERE pubname = 'supabase_realtime' AND schemaname = 'public' AND tablename = 'private_member_conversations'
    ) THEN
      ALTER PUBLICATION supabase_realtime ADD TABLE public.private_member_conversations;
    END IF;

    IF NOT EXISTS (
      SELECT 1 FROM pg_publication_tables
      WHERE pubname = 'supabase_realtime' AND schemaname = 'public' AND tablename = 'chat_notifications'
    ) THEN
      ALTER PUBLICATION supabase_realtime ADD TABLE public.chat_notifications;
    END IF;
  END IF;
END;
$$;
