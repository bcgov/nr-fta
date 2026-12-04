-- =============================================================================
-- FTA code-table changes from the "Future FTA list" client requests (Dec 2026)
--
-- Run as THE (or a DBA) against each environment. Idempotent: each statement
-- only touches rows not already in the target state. The app caches code lists
-- for up to an hour; restart the backend pods to see changes immediately.
--
-- Retiring a code = setting its EXPIRY_DATE. Records that already use it keep
-- it and still display it; it just disappears from the pick lists, and the app
-- refuses it only when a user picks it anew.
-- =============================================================================

-- -----------------------------------------------------------------------------
-- #3  Retire S - Safekeeping Agreement.
-- NOTE: DEPOSIT_TYPE_CODE feeds every deposit list (Security Deposit and Other
-- Deposit on Sale Info, the tenure Details deposits), not only Security Deposit.
-- -----------------------------------------------------------------------------
UPDATE the.deposit_type_code
   SET expiry_date = TRUNC(SYSDATE), update_timestamp = SYSDATE
 WHERE deposit_type_code = 'S'
   AND expiry_date > TRUNC(SYSDATE);

-- -----------------------------------------------------------------------------
-- #44  Retire map notation types.
-- -----------------------------------------------------------------------------
UPDATE the.map_notation_type_code
   SET expiry_date = TRUNC(SYSDATE), update_timestamp = SYSDATE
 WHERE map_notation_type_code IN
       ('CARBON', 'DESIG_AREA', 'EX_PLOTS', 'PART_HARV',
        'REHAB', 'RESEARCH', 'TENDING', 'YIELD')
   AND expiry_date > TRUNC(SYSDATE);

-- -----------------------------------------------------------------------------
-- #45  SPECTREE description (was "Specified Tree - Licensee verified").
-- TO CONFIRM with the client: the request says "add to description: Specified
-- Tree Legal"; this replaces the wording.
-- -----------------------------------------------------------------------------
UPDATE the.map_notation_type_code
   SET description = 'Specified Tree - Legal', update_timestamp = SYSDATE
 WHERE map_notation_type_code = 'SPECTREE';

-- Also: TRANS_FA52's description starts with a stray TAB character.
UPDATE the.map_notation_type_code
   SET description = LTRIM(description, CHR(9) || ' '), update_timestamp = SYSDATE
 WHERE map_notation_type_code = 'TRANS_FA52'
   AND description <> LTRIM(description, CHR(9) || ' ');

-- -----------------------------------------------------------------------------
-- #46  New map notation types (codes are at most 10 characters).
-- -----------------------------------------------------------------------------
INSERT INTO the.map_notation_type_code
       (map_notation_type_code, description, effective_date, expiry_date, update_timestamp)
SELECT v.code, v.description, TRUNC(SYSDATE), DATE '9999-12-31', SYSDATE
  FROM (SELECT 'WEATHER'   AS code, 'Weather Station'          AS description FROM dual UNION ALL
        SELECT 'COMM_SITE',          'Communication Site-Forest'               FROM dual UNION ALL
        SELECT 'HELIPAD',            'Helipad'                                 FROM dual) v
 WHERE NOT EXISTS (SELECT 1 FROM the.map_notation_type_code m
                    WHERE m.map_notation_type_code = v.code);

-- -----------------------------------------------------------------------------
-- #49-52  New associated-file sources.
-- FILE_SOURCE_CODE is VARCHAR2(1), so "RRS" and "BCER" can't be the codes.
-- Unused letters: G, I, J, Q, T, U, Z. TO CONFIRM with the client:
--   T = Resource Roads System (RRS)   G = BC Energy Regulator (BCER)
-- -----------------------------------------------------------------------------
INSERT INTO the.file_source_code
       (file_source_code, description, effective_date, expiry_date, update_timestamp)
SELECT v.code, v.description, TRUNC(SYSDATE), DATE '9999-12-31', SYSDATE
  FROM (SELECT 'T' AS code, 'Resource Roads System (RRS)' AS description FROM dual UNION ALL
        SELECT 'G',         'BC Energy Regulator (BCER)'                 FROM dual) v
 WHERE NOT EXISTS (SELECT 1 FROM the.file_source_code f WHERE f.file_source_code = v.code);

-- -----------------------------------------------------------------------------
-- #53-59  Associated-file source names.
-- -----------------------------------------------------------------------------
UPDATE the.file_source_code f
   SET description = (SELECT v.description FROM (
         SELECT 'A' AS code, 'Ministry of Agriculture' AS description FROM dual UNION ALL
         SELECT 'D', 'Ministry of Economic Development and Tourism'    FROM dual UNION ALL
         SELECT 'F', 'Forest Tenure Administration'              FROM dual UNION ALL
         SELECT 'H', 'Ministry of Transportation and Infrastructure'   FROM dual UNION ALL
         SELECT 'N', 'Ministry of Indigenous Relations and Reconciliation' FROM dual UNION ALL
         SELECT 'P', 'Ministry of Water, Land and Natural Resource Operations' FROM dual) v
        WHERE v.code = f.file_source_code),
       update_timestamp = SYSDATE
 WHERE f.file_source_code IN ('A', 'D', 'F', 'H', 'N', 'P');

COMMIT;

-- -----------------------------------------------------------------------------
-- #41  New mark status EX - Expired (for expired PTMs).
-- Run these inserts BEFORE the FTA_520_CANCEL_MARK change in
-- 2026-12-fta-520-cancel-mark-ex.sql. EX is deliberately NOT added to
-- HARVEST_AUTH_STATUS_CODE (it would appear in cutting-permit status lists).
-- PRIVATE_MARK_STATUS_CODE is referenced by PRIVATE_MARK_CERTIFICATE and
-- TMBR_MARK_AMEND; MARK_STATUS_CODE gets the row too so TIMBER_MARK's copy
-- (trigger FTA_SYNC_PMC_TM) has a description. No existing rows are changed.
-- -----------------------------------------------------------------------------
INSERT INTO the.private_mark_status_code
       (private_mark_status_code, description, effective_date, expiry_date, update_timestamp)
SELECT 'EX', 'Expired', TRUNC(SYSDATE), DATE '9999-12-31', SYSDATE FROM dual
 WHERE NOT EXISTS (SELECT 1 FROM the.private_mark_status_code WHERE private_mark_status_code = 'EX');

INSERT INTO the.mark_status_code
       (mark_status_code, description, effective_date, expiry_date, update_timestamp)
SELECT 'EX', 'Expired', TRUNC(SYSDATE), DATE '9999-12-31', SYSDATE FROM dual
 WHERE NOT EXISTS (SELECT 1 FROM the.mark_status_code WHERE mark_status_code = 'EX');

COMMIT;

-- -----------------------------------------------------------------------------
-- #12  Restored batch job "cp-postponement" (HP -> HI when a postponement
-- expires) calls this package. Use the role the app's proxy user gets its
-- grants through. The package runs with owner's rights; nothing else needed.
-- The job stays off until FTA_BATCH_CP_POSTPONEMENT_CRON is set in the
-- batch-schedules ConfigMap.
-- -----------------------------------------------------------------------------
GRANT EXECUTE ON THE.FTA_902_CP_POSTPONEMENT TO FSA_FTA_READ_WRITE_ROLE;

-- -----------------------------------------------------------------------------
-- #13  Editing a tenure note (its author or an Administrator). Legacy notes were
-- append-only, so the role has only SELECT and INSERT on PROVFOREST_NOTE; without
-- this grant every note edit fails with ORA-01031 (a 500 in the app).
-- -----------------------------------------------------------------------------
GRANT UPDATE ON THE.PROVFOREST_NOTE TO FSA_FTA_READ_WRITE_ROLE;
