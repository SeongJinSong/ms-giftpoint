package com.musinsa.giftpoint.domain.common;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import lombok.Getter;

import java.time.LocalDateTime;

/**
 * 생성/수정 시각 공통 컬럼
 * - 모든 엔티티에서 상속하여 사용
 */
@Getter
@MappedSuperclass
public abstract class BaseTimeEntity {

    // 생성 시각
    @Column(name = "created_at", nullable = false, updatable = false)
    protected LocalDateTime createdAt;

    // 수정 시각
    @Column(name = "updated_at", nullable = false)
    protected LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}


