-- #2 (BR-WS-03): Dọn dữ liệu cũ. Người không còn là thành viên ACTIVE của workspace
-- thì mọi dòng project_member ACTIVE của họ trong workspace đó chuyển sang REMOVED.
UPDATE project_member pm
SET status = 'REMOVED',
    updated_at = now()
FROM project p
WHERE pm.project_id = p.id
  AND pm.status = 'ACTIVE'
  AND NOT EXISTS (
      SELECT 1
      FROM workspace_member wm
      WHERE wm.workspace_id = p.workspace_id
        AND wm.user_id = pm.user_id
        AND wm.status = 'ACTIVE'
  );
