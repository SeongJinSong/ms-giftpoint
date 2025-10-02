package com.ms.giftpoint.domain.point.repository;

import com.ms.giftpoint.domain.point.entity.PointConfig;
import com.ms.giftpoint.domain.point.enums.ConfigKey;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PointConfigRepository extends JpaRepository<PointConfig, ConfigKey> {
}