-- liquibase formatted sql
--
-- Brings a database of the released 4.1.0 to 4.1.1. The first change was first written in update_db_forms-4.0.2-4.1.0.sql, after 4.1.0 was
-- built: a database already at 4.1.0 never runs a script whose target is 4.1.0 or below. The guards mark a change that is already there
-- as ran.
--

-- changeset forms:update_db_forms-4.1.0-4.1.1.sql-lucene-lock-is-locked-postgreSQL dbms:postgresql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment LUT-36237 : on PostgreSQL, update_db_forms-3.1.1-3.1.2.sql created is_locked as boolean and the 4.0.2 changeset skips an existing table, so LockDAO (is_locked=1 / 0) fails. Converts it to smallint as in create_db_forms.sql, keeping the lock row (true becomes 1, false and null become 0); skipped where the column is not boolean
-- precondition-sql-check expectedResult:1 SELECT COUNT(1) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA=current_schema() AND TABLE_NAME='forms_lucene_lock' AND COLUMN_NAME='is_locked' AND DATA_TYPE='boolean';
-- comment formerly update_db_forms-4.0.2-4.1.0.sql-lucene-lock-is-locked-postgreSQL
ALTER TABLE forms_lucene_lock ALTER COLUMN is_locked DROP DEFAULT;
ALTER TABLE forms_lucene_lock ALTER COLUMN is_locked TYPE smallint USING ( CASE WHEN is_locked THEN 1 ELSE 0 END );

-- changeset forms:update_db_forms-4.1.0-4.1.1.sql-unit-assignments-of-removed-responses
-- preconditions onFail:MARK_RAN onError:MARK_RAN
-- comment Same clean-up as in update_db_forms-4.0.2-4.1.0.sql: until 4.1.1 the removal of a response left its assignments.
-- precondition-table-exists table:unittree_unit_assignment
DELETE FROM unittree_unit_assignment WHERE resource_type = 'FORMS_FORM_RESPONSE' AND NOT EXISTS ( SELECT 1 FROM forms_response r WHERE r.id_response = unittree_unit_assignment.id_resource );

-- changeset forms:update_db_forms-4.1.0-4.1.1.sql-user-assignments-of-removed-responses
-- preconditions onFail:MARK_RAN onError:MARK_RAN
-- comment Same clean-up as in update_db_forms-4.0.2-4.1.0.sql: until 4.1.1 the removal of a response left its assignments.
-- precondition-table-exists table:userassignment_resource_user
DELETE FROM userassignment_resource_user WHERE resource_type = 'FORMS_FORM_RESPONSE' AND NOT EXISTS ( SELECT 1 FROM forms_response r WHERE r.id_response = userassignment_resource_user.id_resource );
