-- Run with psql as a role that can read operation alarms and create views in the app schema.
-- Dev:  -v app_schema=app_dev  -v operation_schema=operation_dev  -v app_role=<app DB role>
-- Prod: -v app_schema=app_prod -v operation_schema=operation_prod -v app_role=<app DB role>
\set ON_ERROR_STOP on

BEGIN;

CREATE OR REPLACE VIEW :"app_schema".official_notice_member_statuses AS
SELECT n.notice_id, n.user_id, COALESCE(bool_or(n.is_read), false) AS is_read
FROM :"app_schema".notifications n
JOIN :"operation_schema".alarms first_send
  ON first_send.notice_id = n.notice_id
 AND first_send.is_reminder = false
WHERE n.notification_category = 'OFFICIAL_NOTICE'
  AND n.created_at >= first_send.intended_at
  AND CASE first_send.action
      WHEN 'SEND' THEN first_send.targets::jsonb ? n.user_id::text
      -- Broadcasts have no stored recipient IDs; include only registrations at first send.
      WHEN 'SEND_ALL' THEN EXISTS (
          SELECT 1 FROM :"app_schema".app_users u
          WHERE u.user_id = n.user_id
            AND u.created_at <= COALESCE(first_send.send_at, first_send.intended_at)
      )
      ELSE false
  END
GROUP BY n.notice_id, n.user_id;

GRANT SELECT ON :"app_schema".official_notice_member_statuses TO :"app_role";

COMMIT;
