-- ============================================================================
-- Taaruf Live Public Chat — Add `bubble_color` column for user-selected bubble color
-- Version: 20261209000000
-- ============================================================================

ALTER TABLE public.live_chat_messages
  ADD COLUMN IF NOT EXISTS bubble_color TEXT NOT NULL DEFAULT 'default';

NOTIFY pgrst, 'reload schema';
