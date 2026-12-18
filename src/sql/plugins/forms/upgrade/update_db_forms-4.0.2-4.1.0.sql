-- liquibase formatted sql
-- changeset forms:update_db_forms-4.0.2-4.1.0.sql dbms:mariadb,mysql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment Layout of the questions of a step in the front office: 1 one column, 2 two columns
-- precondition-sql-check expectedResult:0 SELECT COUNT(1) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA=database() AND TABLE_NAME='forms_step' AND COLUMN_NAME='layout';
ALTER TABLE forms_step ADD COLUMN layout SMALLINT default 1 NOT NULL;

-- changeset forms:update_db_forms-4.0.2-4.1.0.sql-postgreSQL dbms:postgresql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment PostgreSQL (database() does not exist there): Layout of the questions of a step in the front office: 1 one column, 2 two columns
-- precondition-sql-check expectedResult:0 SELECT COUNT(1) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA=current_schema() AND TABLE_NAME='forms_step' AND COLUMN_NAME='layout';
ALTER TABLE forms_step ADD COLUMN layout SMALLINT default 1 NOT NULL;

-- changeset forms:update_db_forms-4.0.2-4.1.0.sql-group-layout dbms:mariadb,mysql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment Layout of the questions of a group in the front office: 1 one column, 2 two columns
-- precondition-sql-check expectedResult:0 SELECT COUNT(1) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA=database() AND TABLE_NAME='forms_group' AND COLUMN_NAME='layout';
ALTER TABLE forms_group ADD COLUMN layout SMALLINT default 1 NOT NULL;

-- changeset forms:update_db_forms-4.0.2-4.1.0.sql-group-layout-postgreSQL dbms:postgresql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment PostgreSQL (database() does not exist there): Layout of the questions of a group in the front office: 1 one column, 2 two columns
-- precondition-sql-check expectedResult:0 SELECT COUNT(1) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA=current_schema() AND TABLE_NAME='forms_group' AND COLUMN_NAME='layout';
ALTER TABLE forms_group ADD COLUMN layout SMALLINT default 1 NOT NULL;

-- changeset forms:update_db_forms-4.0.2-4.1.0.sql-display-column dbms:mariadb,mysql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment Column of the parent step or group where a question or a group is placed, starting at 1
-- precondition-sql-check expectedResult:0 SELECT COUNT(1) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA=database() AND TABLE_NAME='forms_display' AND COLUMN_NAME='display_column';
ALTER TABLE forms_display ADD COLUMN display_column SMALLINT default 1 NOT NULL;

-- changeset forms:update_db_forms-4.0.2-4.1.0.sql-display-column-postgreSQL dbms:postgresql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment PostgreSQL (database() does not exist there): Column of the parent step or group where a question or a group is placed, starting at 1
-- precondition-sql-check expectedResult:0 SELECT COUNT(1) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA=current_schema() AND TABLE_NAME='forms_display' AND COLUMN_NAME='display_column';
ALTER TABLE forms_display ADD COLUMN display_column SMALLINT default 1 NOT NULL;

-- changeset forms:update_db_forms-4.0.2-4.1.0.sql-lucene-lock-columns-mariaDB-mySQL dbms:mariadb,mysql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment Instance names longer than 50 characters (moved from update_db_forms-4.0.1-4.0.2.sql: plugin-forms 4.0.2 is released, a site already in 4.0.2 never plays that file again)
ALTER TABLE forms_lucene_lock MODIFY instance_name VARCHAR(255);
ALTER TABLE forms_lucene_lock MODIFY index_name VARCHAR(255);
ALTER TABLE forms_lucene_lock MODIFY uuid VARCHAR(255);

-- changeset forms:update_db_forms-4.0.2-4.1.0.sql-lucene-lock-columns-postgreSQL dbms:postgresql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment Same change in the PostgreSQL syntax (MODIFY does not exist there)
ALTER TABLE forms_lucene_lock ALTER COLUMN instance_name TYPE VARCHAR(255);
ALTER TABLE forms_lucene_lock ALTER COLUMN index_name TYPE VARCHAR(255);
ALTER TABLE forms_lucene_lock ALTER COLUMN uuid TYPE VARCHAR(255);

-- changeset forms:update_db_forms-4.0.2-4.1.0.sql-lucene-lock-is-locked-postgreSQL dbms:postgresql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment LUT-36237 : on PostgreSQL, update_db_forms-3.1.1-3.1.2.sql created is_locked as boolean and the 4.0.2 changeset skips an existing table, so LockDAO (is_locked=1 / 0) fails. Converts it to smallint as in create_db_forms.sql, keeping the lock row (true becomes 1, false and null become 0); skipped where the column is not boolean
-- precondition-sql-check expectedResult:1 SELECT COUNT(1) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA=current_schema() AND TABLE_NAME='forms_lucene_lock' AND COLUMN_NAME='is_locked' AND DATA_TYPE='boolean';
ALTER TABLE forms_lucene_lock ALTER COLUMN is_locked DROP DEFAULT;
ALTER TABLE forms_lucene_lock ALTER COLUMN is_locked TYPE smallint USING ( CASE WHEN is_locked THEN 1 ELSE 0 END );

-- changeset forms:update_db_forms-4.0.2-4.1.0.sql-admin-right-group
-- preconditions onFail:MARK_RAN onError:WARN
-- comment Feature group of the forms rights (moved from update_db_forms-4.0.1-4.0.2.sql for the same reason); no right is granted
UPDATE core_admin_right SET id_feature_group = 'APPLICATIONS' WHERE id_right IN ( 'FORMS_MANAGEMENT', 'FORMS_MULTIVIEW', 'FORMS_CATEGORIES', 'FORMS_SEARCH_INDEXATION' );

-- changeset forms:update_db_forms-4.0.2-4.1.0.sql-decode-entities
-- preconditions onFail:MARK_RAN onError:WARN
-- comment LUT-34111 : decodes, once, the HTML entities the removed input filter of lutece-core 8 (sanitizeFilterMode, LUT-34109) wrote into the plain text values of the forms. The values typed with the rich text editor (unavailable and end messages, group description) are left as they are. Moved from update_db_forms-4.0.1-4.0.2.sql (not in the released 4.0.2): skipped where a develop build already ran it under its former id.
-- precondition-sql-check expectedResult:0 SELECT COUNT(1) FROM DATABASECHANGELOG WHERE ID='update_db_forms-4.0.1-4.0.2.sql-decode-entities';
UPDATE forms_form SET title = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(title, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE title LIKE '%&%;%';
UPDATE forms_form SET description = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(description, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE description LIKE '%&%;%';
UPDATE forms_form SET breadcrumb_name = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(breadcrumb_name, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE breadcrumb_name LIKE '%&%;%';
UPDATE forms_form SET label_final_button = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(label_final_button, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE label_final_button LIKE '%&%;%';
UPDATE forms_form SET return_url = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(return_url, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE return_url LIKE '%&%;%';
UPDATE forms_step SET title = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(title, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE title LIKE '%&%;%';
UPDATE forms_step SET description = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(description, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE description LIKE '%&%;%';
UPDATE forms_question SET title = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(title, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE title LIKE '%&%;%';
UPDATE forms_question SET description = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(description, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE description LIKE '%&%;%';
UPDATE forms_question SET column_title = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(column_title, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE column_title LIKE '%&%;%';
UPDATE forms_group SET title = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(title, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE title LIKE '%&%;%';
UPDATE forms_group SET iteration_add_label = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(iteration_add_label, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE iteration_add_label LIKE '%&%;%';
UPDATE forms_group SET iteration_remove_label = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(iteration_remove_label, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE iteration_remove_label LIKE '%&%;%';
UPDATE forms_control SET error_message = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(error_message, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE error_message LIKE '%&%;%';
UPDATE forms_message SET label_end_message_button = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(label_end_message_button, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE label_end_message_button LIKE '%&%;%';
UPDATE forms_category SET name = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(name, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE name LIKE '%&%;%';

-- changeset forms:update_db_forms-4.0.2-4.1.0.sql-group-id-step-index dbms:mariadb,mysql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment Index on forms_group.id_step: index_fg_id_step was declared on forms_question, so forms_group had none. A site upgraded from v7 may already have it
-- precondition-sql-check expectedResult:0 SELECT COUNT(1) FROM INFORMATION_SCHEMA.STATISTICS WHERE TABLE_SCHEMA=database() AND TABLE_NAME='forms_group' AND INDEX_NAME='index_fgroup_id_step';
CREATE INDEX index_fgroup_id_step ON forms_group ( id_step );

-- changeset forms:update_db_forms-4.0.2-4.1.0.sql-group-id-step-index-postgreSQL dbms:postgresql,hsqldb
-- comment PostgreSQL and HSQLDB (database() does not exist there): index on forms_group.id_step, skipped where it already exists
CREATE INDEX IF NOT EXISTS index_fgroup_id_step ON forms_group ( id_step );

-- changeset forms:update_db_forms-4.0.2-4.1.0.sql-workflow-orphans-1
-- preconditions onFail:MARK_RAN onError:MARK_RAN
-- comment Workflow rows of responses that no longer exist, left by the removal of a form (it cleaned its current workflow only): rows written by a task for such a history go first, then the rows keyed by the response, then the history and the resource; each changeset runs only where its tables exist
-- precondition-table-exists table:workflow_assignment_history
-- precondition-table-exists table:workflow_resource_history
DELETE FROM workflow_assignment_history WHERE id_history IN ( SELECT h.id_history FROM workflow_resource_history h WHERE h.resource_type = 'FORMS_FORM_RESPONSE' AND NOT EXISTS ( SELECT 1 FROM forms_response r WHERE r.id_response = h.id_resource ) );

-- changeset forms:update_db_forms-4.0.2-4.1.0.sql-workflow-orphans-2
-- preconditions onFail:MARK_RAN onError:MARK_RAN
-- precondition-table-exists table:workflow_resource_user_history
-- precondition-table-exists table:workflow_resource_history
DELETE FROM workflow_resource_user_history WHERE id_history IN ( SELECT h.id_history FROM workflow_resource_history h WHERE h.resource_type = 'FORMS_FORM_RESPONSE' AND NOT EXISTS ( SELECT 1 FROM forms_response r WHERE r.id_response = h.id_resource ) );

-- changeset forms:update_db_forms-4.0.2-4.1.0.sql-workflow-orphans-3
-- preconditions onFail:MARK_RAN onError:MARK_RAN
-- precondition-table-exists table:workflow_task_comment_value
-- precondition-table-exists table:workflow_resource_history
DELETE FROM workflow_task_comment_value WHERE id_history IN ( SELECT h.id_history FROM workflow_resource_history h WHERE h.resource_type = 'FORMS_FORM_RESPONSE' AND NOT EXISTS ( SELECT 1 FROM forms_response r WHERE r.id_response = h.id_resource ) );

-- changeset forms:update_db_forms-4.0.2-4.1.0.sql-workflow-orphans-4
-- preconditions onFail:MARK_RAN onError:MARK_RAN
-- precondition-table-exists table:task_alert
-- precondition-table-exists table:workflow_resource_history
DELETE FROM task_alert WHERE id_history IN ( SELECT h.id_history FROM workflow_resource_history h WHERE h.resource_type = 'FORMS_FORM_RESPONSE' AND NOT EXISTS ( SELECT 1 FROM forms_response r WHERE r.id_response = h.id_resource ) );

-- changeset forms:update_db_forms-4.0.2-4.1.0.sql-workflow-orphans-5
-- preconditions onFail:MARK_RAN onError:MARK_RAN
-- precondition-table-exists table:workflow_task_assign_user_information
-- precondition-table-exists table:workflow_resource_history
DELETE FROM workflow_task_assign_user_information WHERE id_history IN ( SELECT h.id_history FROM workflow_resource_history h WHERE h.resource_type = 'FORMS_FORM_RESPONSE' AND NOT EXISTS ( SELECT 1 FROM forms_response r WHERE r.id_response = h.id_resource ) );

-- changeset forms:update_db_forms-4.0.2-4.1.0.sql-workflow-orphans-6
-- preconditions onFail:MARK_RAN onError:MARK_RAN
-- precondition-table-exists table:workflow_task_change_state_information
-- precondition-table-exists table:workflow_resource_history
DELETE FROM workflow_task_change_state_information WHERE id_history IN ( SELECT h.id_history FROM workflow_resource_history h WHERE h.resource_type = 'FORMS_FORM_RESPONSE' AND NOT EXISTS ( SELECT 1 FROM forms_response r WHERE r.id_response = h.id_resource ) );

-- changeset forms:update_db_forms-4.0.2-4.1.0.sql-workflow-orphans-7
-- preconditions onFail:MARK_RAN onError:MARK_RAN
-- precondition-table-exists table:workflow_task_choose_state_information
-- precondition-table-exists table:workflow_resource_history
DELETE FROM workflow_task_choose_state_information WHERE id_history IN ( SELECT h.id_history FROM workflow_resource_history h WHERE h.resource_type = 'FORMS_FORM_RESPONSE' AND NOT EXISTS ( SELECT 1 FROM forms_response r WHERE r.id_response = h.id_resource ) );

-- changeset forms:update_db_forms-4.0.2-4.1.0.sql-workflow-orphans-8
-- preconditions onFail:MARK_RAN onError:MARK_RAN
-- precondition-table-exists table:workflow_task_complete_response
-- precondition-table-exists table:workflow_resource_history
DELETE FROM workflow_task_complete_response WHERE id_history IN ( SELECT h.id_history FROM workflow_resource_history h WHERE h.resource_type = 'FORMS_FORM_RESPONSE' AND NOT EXISTS ( SELECT 1 FROM forms_response r WHERE r.id_response = h.id_resource ) );

-- changeset forms:update_db_forms-4.0.2-4.1.0.sql-workflow-orphans-9
-- preconditions onFail:MARK_RAN onError:MARK_RAN
-- precondition-table-exists table:workflow_task_complete_response_history
-- precondition-table-exists table:workflow_resource_history
DELETE FROM workflow_task_complete_response_history WHERE id_history IN ( SELECT h.id_history FROM workflow_resource_history h WHERE h.resource_type = 'FORMS_FORM_RESPONSE' AND NOT EXISTS ( SELECT 1 FROM forms_response r WHERE r.id_response = h.id_resource ) );

-- changeset forms:update_db_forms-4.0.2-4.1.0.sql-workflow-orphans-10
-- preconditions onFail:MARK_RAN onError:MARK_RAN
-- precondition-table-exists table:workflow_task_complete_response_value
-- precondition-table-exists table:workflow_resource_history
DELETE FROM workflow_task_complete_response_value WHERE id_history IN ( SELECT h.id_history FROM workflow_resource_history h WHERE h.resource_type = 'FORMS_FORM_RESPONSE' AND NOT EXISTS ( SELECT 1 FROM forms_response r WHERE r.id_response = h.id_resource ) );

-- changeset forms:update_db_forms-4.0.2-4.1.0.sql-workflow-orphans-11
-- preconditions onFail:MARK_RAN onError:MARK_RAN
-- precondition-table-exists table:workflow_task_forms_editresponse_history
-- precondition-table-exists table:workflow_resource_history
DELETE FROM workflow_task_forms_editresponse_history WHERE id_history IN ( SELECT h.id_history FROM workflow_resource_history h WHERE h.resource_type = 'FORMS_FORM_RESPONSE' AND NOT EXISTS ( SELECT 1 FROM forms_response r WHERE r.id_response = h.id_resource ) );

-- changeset forms:update_db_forms-4.0.2-4.1.0.sql-workflow-orphans-12
-- preconditions onFail:MARK_RAN onError:MARK_RAN
-- precondition-table-exists table:workflow_task_notify_gru_history
-- precondition-table-exists table:workflow_resource_history
DELETE FROM workflow_task_notify_gru_history WHERE id_history IN ( SELECT h.id_history FROM workflow_resource_history h WHERE h.resource_type = 'FORMS_FORM_RESPONSE' AND NOT EXISTS ( SELECT 1 FROM forms_response r WHERE r.id_response = h.id_resource ) );

-- changeset forms:update_db_forms-4.0.2-4.1.0.sql-workflow-orphans-13
-- preconditions onFail:MARK_RAN onError:MARK_RAN
-- precondition-table-exists table:workflow_task_resubmit_response
-- precondition-table-exists table:workflow_resource_history
DELETE FROM workflow_task_resubmit_response WHERE id_history IN ( SELECT h.id_history FROM workflow_resource_history h WHERE h.resource_type = 'FORMS_FORM_RESPONSE' AND NOT EXISTS ( SELECT 1 FROM forms_response r WHERE r.id_response = h.id_resource ) );

-- changeset forms:update_db_forms-4.0.2-4.1.0.sql-workflow-orphans-14
-- preconditions onFail:MARK_RAN onError:MARK_RAN
-- precondition-table-exists table:workflow_task_resubmit_response_history
-- precondition-table-exists table:workflow_resource_history
DELETE FROM workflow_task_resubmit_response_history WHERE id_history IN ( SELECT h.id_history FROM workflow_resource_history h WHERE h.resource_type = 'FORMS_FORM_RESPONSE' AND NOT EXISTS ( SELECT 1 FROM forms_response r WHERE r.id_response = h.id_resource ) );

-- changeset forms:update_db_forms-4.0.2-4.1.0.sql-workflow-orphans-15
-- preconditions onFail:MARK_RAN onError:MARK_RAN
-- precondition-table-exists table:workflow_task_resubmit_response_value
-- precondition-table-exists table:workflow_resource_history
DELETE FROM workflow_task_resubmit_response_value WHERE id_history IN ( SELECT h.id_history FROM workflow_resource_history h WHERE h.resource_type = 'FORMS_FORM_RESPONSE' AND NOT EXISTS ( SELECT 1 FROM forms_response r WHERE r.id_response = h.id_resource ) );

-- changeset forms:update_db_forms-4.0.2-4.1.0.sql-workflow-orphans-16
-- preconditions onFail:MARK_RAN onError:MARK_RAN
-- precondition-table-exists table:workflow_task_unittree_information
-- precondition-table-exists table:workflow_resource_history
DELETE FROM workflow_task_unittree_information WHERE id_history IN ( SELECT h.id_history FROM workflow_resource_history h WHERE h.resource_type = 'FORMS_FORM_RESPONSE' AND NOT EXISTS ( SELECT 1 FROM forms_response r WHERE r.id_response = h.id_resource ) );

-- changeset forms:update_db_forms-4.0.2-4.1.0.sql-workflow-orphans-17
-- preconditions onFail:MARK_RAN onError:MARK_RAN
-- precondition-table-exists table:workflow_task_upload_files
-- precondition-table-exists table:workflow_resource_history
DELETE FROM workflow_task_upload_files WHERE id_history IN ( SELECT h.id_history FROM workflow_resource_history h WHERE h.resource_type = 'FORMS_FORM_RESPONSE' AND NOT EXISTS ( SELECT 1 FROM forms_response r WHERE r.id_response = h.id_resource ) );

-- changeset forms:update_db_forms-4.0.2-4.1.0.sql-workflow-orphans-18
-- preconditions onFail:MARK_RAN onError:MARK_RAN
-- precondition-table-exists table:workflow_task_upload_history
-- precondition-table-exists table:workflow_resource_history
DELETE FROM workflow_task_upload_history WHERE id_history IN ( SELECT h.id_history FROM workflow_resource_history h WHERE h.resource_type = 'FORMS_FORM_RESPONSE' AND NOT EXISTS ( SELECT 1 FROM forms_response r WHERE r.id_response = h.id_resource ) );

-- changeset forms:update_db_forms-4.0.2-4.1.0.sql-workflow-orphans-19
-- preconditions onFail:MARK_RAN onError:MARK_RAN
-- precondition-table-exists table:unittree_unit_assignment
DELETE FROM unittree_unit_assignment WHERE resource_type = 'FORMS_FORM_RESPONSE' AND NOT EXISTS ( SELECT 1 FROM forms_response r WHERE r.id_response = unittree_unit_assignment.id_resource );

-- changeset forms:update_db_forms-4.0.2-4.1.0.sql-workflow-orphans-20
-- preconditions onFail:MARK_RAN onError:MARK_RAN
-- precondition-table-exists table:userassignment_resource_user
DELETE FROM userassignment_resource_user WHERE resource_type = 'FORMS_FORM_RESPONSE' AND NOT EXISTS ( SELECT 1 FROM forms_response r WHERE r.id_response = userassignment_resource_user.id_resource );

-- changeset forms:update_db_forms-4.0.2-4.1.0.sql-workflow-orphans-21
-- preconditions onFail:MARK_RAN onError:MARK_RAN
-- precondition-table-exists table:workflow_resource_workgroup
DELETE FROM workflow_resource_workgroup WHERE resource_type = 'FORMS_FORM_RESPONSE' AND NOT EXISTS ( SELECT 1 FROM forms_response r WHERE r.id_response = workflow_resource_workgroup.id_resource );

-- changeset forms:update_db_forms-4.0.2-4.1.0.sql-workflow-orphans-22
-- preconditions onFail:MARK_RAN onError:MARK_RAN
-- precondition-table-exists table:workflow_resource_history
DELETE FROM workflow_resource_history WHERE resource_type = 'FORMS_FORM_RESPONSE' AND NOT EXISTS ( SELECT 1 FROM forms_response r WHERE r.id_response = workflow_resource_history.id_resource );

-- changeset forms:update_db_forms-4.0.2-4.1.0.sql-workflow-orphans-23
-- preconditions onFail:MARK_RAN onError:MARK_RAN
-- precondition-table-exists table:workflow_resource_workflow
DELETE FROM workflow_resource_workflow WHERE resource_type = 'FORMS_FORM_RESPONSE' AND NOT EXISTS ( SELECT 1 FROM forms_response r WHERE r.id_response = workflow_resource_workflow.id_resource );
