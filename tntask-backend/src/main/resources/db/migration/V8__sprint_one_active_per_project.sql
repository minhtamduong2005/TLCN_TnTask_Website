-- #13: mỗi project chỉ có tối đa một Sprint ACTIVE (trước đây chỉ kiểm tra trong code, có thể bị chen ngang)
CREATE UNIQUE INDEX uq_sprint_one_active_per_project ON sprint (project_id) WHERE status = 'ACTIVE';
