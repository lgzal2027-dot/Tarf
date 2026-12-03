-- ============================================================================
-- Taaruf Live Public Chat — Add `text_color` column for user-selected message color
-- Version: 20261207000000
-- ============================================================================

ALTER TABLE public.live_chat_messages
  ADD COLUMN IF NOT EXISTS text_color TEXT NOT NULL DEFAULT 'default';

NOTIFY pgrst, 'reload schema';
