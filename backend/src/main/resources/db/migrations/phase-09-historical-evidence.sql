-- InfraResolve Phase 9 Migration: Historical Repair Evidence
-- For existing Phase 8 installations only.
-- Fresh installations must use schema.sql and must NOT run this migration again.
--
-- Rollback (safe ONLY before historical evidence references are populated or after backup):
-- BEGIN;
-- ALTER TABLE complaint_history
--     DROP COLUMN IF EXISTS evidence_photo_path;
-- COMMIT;

BEGIN;

ALTER TABLE complaint_history
    ADD COLUMN evidence_photo_path VARCHAR(500);

COMMIT;
