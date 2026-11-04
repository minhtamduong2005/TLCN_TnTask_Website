package com.tntask.modules.sprint.repository;

import com.tntask.modules.sprint.entity.Sprint;
import com.tntask.modules.sprint.entity.SprintStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SprintRepository extends JpaRepository<Sprint, UUID> {

    /**
     * FR-SPR-02: Lấy toàn bộ Sprint của Project, sắp xếp theo ngày bắt đầu tăng dần rồi đến ngày tạo.
     */
    List<Sprint> findByProjectIdOrderByStartDateAscCreatedAtDesc(UUID projectId);

    /**
     * Lấy danh sách Sprint theo trạng thái cụ thể.
     */
    List<Sprint> findByProjectIdAndStatusOrderByStartDateAsc(UUID projectId, SprintStatus status);

    /**
     * Kiểm tra xem Project có Sprint nào đang ở trạng thái chỉ định không (ví dụ kiểm tra ACTIVE duy nhất).
     */
    boolean existsByProjectIdAndStatus(UUID projectId, SprintStatus status);

    /**
     * FR-DASH-01: Đếm số lượng Sprint theo trạng thái trong Project.
     */
    long countByProjectIdAndStatus(UUID projectId, SprintStatus status);

    /**
     * Lấy Sprint đầu tiên đang ở trạng thái chỉ định trong Project.
     */
    Optional<Sprint> findFirstByProjectIdAndStatus(UUID projectId, SprintStatus status);

    /**
     * Tìm Sprint theo ID và Project ID.
     */
    Optional<Sprint> findByIdAndProjectId(UUID id, UUID projectId);
}
