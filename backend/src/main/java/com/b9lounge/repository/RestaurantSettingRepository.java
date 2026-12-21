package com.b9lounge.repository;

import com.b9lounge.entity.RestaurantSetting;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RestaurantSettingRepository extends JpaRepository<RestaurantSetting, Long> {
    Optional<RestaurantSetting> findBySettingKey(String settingKey);
    List<RestaurantSetting> findByCategoryOrderBySettingKeyAsc(String category);
    List<RestaurantSetting> findByIsPublicTrue();
    List<RestaurantSetting> findAllByOrderByCategoryAscSettingKeyAsc();
    boolean existsBySettingKey(String settingKey);
}
