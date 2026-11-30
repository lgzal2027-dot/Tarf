-- ============================================================================
-- Taaruf Card Security, Admin-Exclusive Frames & Social Link Whitelist
-- Database-level enforcement (Triggers + RLS + Advisory Lock for Concurrency)
-- Preserves all existing legacy cards without deleting user data.
-- ============================================================================

-- 1. Seed default admin-approved card policy in app_design_settings (if not already present)
INSERT INTO public.app_design_settings (setting_key, is_published, config, version, updated_by_uid)
VALUES (
  'card_policy',
  true,
  '{
    "default_glow_theme": "PURPLE",
    "default_frame_style": "GLOW",
    "extra_platforms": []
  }'::jsonb,
  1,
  'system'
)
ON CONFLICT (setting_key) DO NOTHING;

-- 2. Strict SQL URL & Social Platform Validator (no blind substring matching)
CREATE OR REPLACE FUNCTION public.validate_and_normalize_social_links(
  p_links jsonb,
  p_extra_platforms jsonb DEFAULT '[]'::jsonb
)
RETURNS jsonb
LANGUAGE plpgsql
STABLE
AS $$
DECLARE
  v_item jsonb;
  v_raw_url text;
  v_url text;
  v_lower text;
  v_without_scheme text;
  v_authority text;
  v_host text;
  v_path_and_query text;
  v_path text;
  v_query text;
  v_first_seg text;
  v_second_seg text;
  v_platform text;
  v_account_id text;
  v_seen_platforms text[] := ARRAY[]::text[];
  v_seen_accounts text[] := ARRAY[]::text[];
  v_shorteners text[] := ARRAY[
    'bit.ly','tinyurl.com','t.co','goo.gl','ow.ly','is.gd','buff.ly',
    'cutt.ly','rb.gy','rebrand.ly','shorturl.at','tiny.cc','lnkd.in',
    'bl.ink','soo.gd','s.id','v.gd','clck.ru'
  ];
  v_extra jsonb;
  v_extra_domain text;
  v_result jsonb := '[]'::jsonb;
BEGIN
  IF p_links IS NULL OR jsonb_typeof(p_links) <> 'array' THEN
    RAISE EXCEPTION 'صيغة روابط التواصل الاجتماعي غير صالحة.'
      USING ERRCODE = '22023';
  END IF;

  FOR v_item IN SELECT * FROM jsonb_array_elements(p_links)
  LOOP
    v_raw_url := btrim(COALESCE(v_item ->> 'url', ''));
    IF v_raw_url = '' THEN
      CONTINUE;
    END IF;

    -- Block whitespace, control characters, dangerous protocols
    IF v_raw_url ~ '[\s[:cntrl:]]' THEN
      RAISE EXCEPTION 'تعذر قبول الرابط: يحتوي على مسافات أو أحرف غير صالحة.'
        USING ERRCODE = '22023';
    END IF;

    v_lower := lower(v_raw_url);
    IF v_lower ~ '^(javascript|data|file|content|intent|mailto|tel|ftp|vbscript):' THEN
      RAISE EXCEPTION 'تعذر قبول الرابط: بروتوكول غير آمن.'
        USING ERRCODE = '22023';
    END IF;

    -- Enforce HTTPS strictly
    IF left(v_lower, 8) <> 'https://' THEN
      RAISE EXCEPTION 'تعذر قبول الرابط: يجب أن يستخدم الرابط بروتوكول HTTPS.'
        USING ERRCODE = '22023';
    END IF;

    -- Block file/app download extensions
    IF v_lower ~ '\.(apk|exe|dmg|zip|rar|msi|bat|sh|ipa)(\?|#|$)' THEN
      RAISE EXCEPTION 'تعذر قبول الرابط: روابط تحميل الملفات والتطبيقات غير مسموح بها.'
        USING ERRCODE = '22023';
    END IF;

    v_without_scheme := substring(v_raw_url FROM 9);
    v_authority := split_part(split_part(split_part(v_without_scheme, '/', 1), '?', 1), '#', 1);

    -- Reject embedded credentials (user:pass@host)
    IF position('@' IN v_authority) > 0 THEN
      RAISE EXCEPTION 'تعذر قبول الرابط: لا يُسمح بوجود بيانات دخول مضمنة داخل الرابط.'
        USING ERRCODE = '22023';
    END IF;

    v_host := lower(split_part(v_authority, ':', 1));

    -- Reject IP literals & shorteners
    IF v_host = '' OR v_host ~ '^[0-9.]+$' OR position('[' IN v_host) > 0 OR v_host = ANY(v_shorteners) THEN
      RAISE EXCEPTION 'تعذر قبول الرابط: الروابط المختصرة أو عناوين IP غير مسموح بها.'
        USING ERRCODE = '22023';
    END IF;

    v_path_and_query := COALESCE(substring(v_without_scheme FROM position('/' IN v_without_scheme)), '');
    v_path := split_part(split_part(v_path_and_query, '?', 1), '#', 1);
    v_query := split_part(split_part(v_path_and_query, '?', 2), '#', 1);
    v_path := regexp_replace(v_path, '/+$', '');
    v_first_seg := lower(split_part(ltrim(v_path, '/'), '/', 1));
    v_second_seg := lower(split_part(ltrim(v_path, '/'), '/', 2));

    v_platform := NULL;
    v_account_id := NULL;

    -- Independent WhatsApp link (preserved as-is)
    IF v_host IN ('wa.me', 'www.wa.me') AND v_first_seg ~ '^[0-9]{6,16}$' THEN
      v_platform := 'WHATSAPP';
      v_account_id := v_first_seg;
    ELSIF v_host IN ('api.whatsapp.com', 'whatsapp.com', 'www.whatsapp.com')
      AND v_query ~ '(^|&)phone=[0-9]{6,16}(&|$)' THEN
      v_platform := 'WHATSAPP';
      v_account_id := substring(v_query FROM 'phone=([0-9]{6,16})');

    -- Instagram
    ELSIF v_host IN ('instagram.com', 'www.instagram.com', 'm.instagram.com', 'instagr.am') THEN
      IF v_first_seg <> '' AND v_first_seg NOT IN ('p','reel','reels','stories','explore','accounts','direct','about','legal','developer','tv','download')
         AND v_first_seg ~ '^[a-z0-9._]{1,30}$' THEN
        v_platform := 'INSTAGRAM';
        v_account_id := v_first_seg;
      END IF;

    -- Facebook
    ELSIF v_host IN ('facebook.com', 'www.facebook.com', 'm.facebook.com', 'web.facebook.com', 'fb.com', 'www.fb.com') THEN
      IF v_first_seg = 'profile.php' AND v_query ~ '(^|&)id=[0-9]{4,30}(&|$)' THEN
        v_platform := 'FACEBOOK';
        v_account_id := 'profile:' || substring(v_query FROM 'id=([0-9]{4,30})');
      ELSIF v_first_seg IN ('people', 'pages', 'p', 'share', 'groups') AND v_second_seg <> '' THEN
        v_platform := 'FACEBOOK';
        v_account_id := v_first_seg || ':' || v_second_seg;
      ELSIF v_first_seg <> '' AND v_first_seg NOT IN ('login','signup','help','privacy','terms','settings','watch','marketplace','sharer.php','home.php') THEN
        v_platform := 'FACEBOOK';
        v_account_id := v_first_seg;
      END IF;

    -- TikTok
    ELSIF v_host IN ('tiktok.com', 'www.tiktok.com', 'm.tiktok.com') THEN
      IF v_first_seg ~ '^@[a-z0-9._]{2,30}$' THEN
        v_platform := 'TIKTOK';
        v_account_id := ltrim(v_first_seg, '@');
      END IF;

    -- Snapchat
    ELSIF v_host IN ('snapchat.com', 'www.snapchat.com', 't.snapchat.com') THEN
      IF v_first_seg IN ('add', 'u') AND v_second_seg ~ '^[a-z0-9._-]{2,30}$' THEN
        v_platform := 'SNAPCHAT';
        v_account_id := v_second_seg;
      ELSIF v_first_seg ~ '^@[a-z0-9._-]{2,30}$' THEN
        v_platform := 'SNAPCHAT';
        v_account_id := ltrim(v_first_seg, '@');
      END IF;

    -- X / Twitter
    ELSIF v_host IN ('x.com', 'www.x.com', 'mobile.x.com', 'twitter.com', 'www.twitter.com', 'mobile.twitter.com') THEN
      IF v_first_seg <> '' AND v_first_seg NOT IN ('home','explore','search','login','signup','i','intent','share','settings','hashtag','notifications','messages')
         AND ltrim(v_first_seg, '@') ~ '^[a-z0-9_]{1,15}$' THEN
        v_platform := 'X';
        v_account_id := ltrim(v_first_seg, '@');
      END IF;

    -- Telegram
    ELSIF v_host IN ('t.me', 'www.t.me', 'telegram.me', 'www.telegram.me', 'telegram.dog') THEN
      IF v_first_seg = 's' AND v_second_seg ~ '^[a-z0-9_]{4,32}$' THEN
        v_platform := 'TELEGRAM';
        v_account_id := v_second_seg;
      ELSIF v_first_seg ~ '^\+[a-z0-9_-]{6,64}$' THEN
        v_platform := 'TELEGRAM';
        v_account_id := v_first_seg;
      ELSIF v_first_seg <> '' AND v_first_seg NOT IN ('share','addstickers','proxy','socks','login','joinchat')
         AND v_first_seg ~ '^[a-z0-9_]{4,32}$' THEN
        v_platform := 'TELEGRAM';
        v_account_id := v_first_seg;
      END IF;

    -- YouTube
    ELSIF v_host IN ('youtube.com', 'www.youtube.com', 'm.youtube.com') THEN
      IF v_first_seg ~ '^@[a-z0-9._-]{2,40}$' THEN
        v_platform := 'YOUTUBE';
        v_account_id := ltrim(v_first_seg, '@');
      ELSIF v_first_seg IN ('channel', 'c', 'user') AND v_second_seg <> '' THEN
        v_platform := 'YOUTUBE';
        v_account_id := v_first_seg || ':' || v_second_seg;
      END IF;

    -- LinkedIn
    ELSIF v_host IN ('linkedin.com', 'www.linkedin.com', 'm.linkedin.com')
       OR v_host ~ '^[a-z]{2}\.linkedin\.com$' THEN
      IF v_first_seg IN ('in', 'company', 'school') AND v_second_seg <> '' THEN
        v_platform := 'LINKEDIN';
        v_account_id := v_first_seg || ':' || v_second_seg;
      END IF;

    -- Admin-configured extra platforms
    ELSE
      IF p_extra_platforms IS NOT NULL AND jsonb_typeof(p_extra_platforms) = 'array' THEN
        FOR v_extra IN SELECT * FROM jsonb_array_elements(p_extra_platforms)
        LOOP
          v_extra_domain := lower(btrim(COALESCE(v_extra ->> 'domain', '')));
          IF v_extra_domain <> '' AND (v_host = v_extra_domain OR v_host = 'www.' || v_extra_domain) AND v_first_seg <> '' THEN
            v_platform := upper(COALESCE(NULLIF(v_extra ->> 'key', ''), 'CUSTOM_' || replace(v_extra_domain, '.', '_')));
            v_account_id := v_first_seg;
            EXIT;
          END IF;
        END LOOP;
      END IF;
    END IF;

    IF v_platform IS NULL OR v_account_id IS NULL THEN
      RAISE EXCEPTION 'تعذر قبول الرابط: هذا الرابط لا ينتمي إلى منصات التواصل الاجتماعي المعتمدة.'
        USING ERRCODE = '22023';
    END IF;

    -- Block duplicate platform inside the same card
    IF v_platform = ANY(v_seen_platforms) THEN
      RAISE EXCEPTION 'هذه المنصة مضافة مسبقاً! لا يمكنك إضافة المنصة نفسها أكثر من مرة داخل بطاقة التعارف.'
        USING ERRCODE = '23505';
    END IF;

    -- Block duplicate normalized account identity inside the same card
    IF (v_platform || ':' || v_account_id) = ANY(v_seen_accounts) THEN
      RAISE EXCEPTION 'هذا الحساب مضاف مسبقاً داخل بطاقة التعارف.'
        USING ERRCODE = '23505';
    END IF;

    v_seen_platforms := array_append(v_seen_platforms, v_platform);
    v_seen_accounts := array_append(v_seen_accounts, v_platform || ':' || v_account_id);
    v_result := v_result || jsonb_build_array(
      jsonb_build_object(
        'platform', CASE WHEN v_platform IN ('WHATSAPP','INSTAGRAM','SNAPCHAT','TIKTOK','TELEGRAM','FACEBOOK','X','YOUTUBE','LINKEDIN') THEN v_platform ELSE 'OTHER' END,
        'url', v_raw_url
      )
    );
  END LOOP;

  RETURN v_result;
END;
$$;

-- 3. Trigger enforcing:
--    (a) Admin-only card frame selection (regular users automatically receive approved frame)
--    (b) Strict social link whitelist & duplicate platform/account blocking on INSERT/UPDATE
--    (c) Transactional advisory lock preventing concurrent duplicate race conditions
--    (d) Preservation of legacy cards when social_links is untouched
CREATE OR REPLACE FUNCTION public.enforce_ads_security_and_links()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_policy jsonb;
  v_default_glow text;
  v_default_frame text;
  v_extra_platforms jsonb;
BEGIN
  -- Serialize concurrent writes for the same card/owner within this transaction
  PERFORM pg_advisory_xact_lock(hashtext(COALESCE(NEW.owner_uid, '') || ':' || COALESCE(NEW.id::text, 'new')));

  SELECT config INTO v_policy
  FROM public.app_design_settings
  WHERE setting_key = 'card_policy'
  LIMIT 1;

  v_default_glow := COALESCE(NULLIF(v_policy ->> 'default_glow_theme', ''), 'PURPLE');
  v_default_frame := COALESCE(NULLIF(v_policy ->> 'default_frame_style', ''), 'GLOW');
  v_extra_platforms := COALESCE(v_policy -> 'extra_platforms', '[]'::jsonb);

  -- Enforce admin-exclusive card frame control
  IF NOT public.is_admin() THEN
    IF TG_OP = 'INSERT' THEN
      NEW.glow_theme := v_default_glow;
      NEW.frame_style := v_default_frame;
      NEW.is_verified := false;
    ELSIF TG_OP = 'UPDATE' THEN
      NEW.glow_theme := OLD.glow_theme;
      NEW.frame_style := OLD.frame_style;
      NEW.is_verified := OLD.is_verified;
    END IF;
  END IF;

  -- Enforce strict social link whitelist & no duplicates on INSERT or whenever social_links changes
  IF TG_OP = 'INSERT' OR (TG_OP = 'UPDATE' AND NEW.social_links IS DISTINCT FROM OLD.social_links) THEN
    NEW.social_links := public.validate_and_normalize_social_links(NEW.social_links, v_extra_platforms);
  END IF;

  RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_enforce_ads_security_and_links ON public.ads;
CREATE TRIGGER trg_enforce_ads_security_and_links
  BEFORE INSERT OR UPDATE ON public.ads
  FOR EACH ROW
  EXECUTE FUNCTION public.enforce_ads_security_and_links();
