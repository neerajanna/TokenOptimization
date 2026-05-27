package com.tokenplatform.analytics.repository;

import com.tokenplatform.analytics.entity.UsageSummary;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UsageSummaryRepository extends JpaRepository<UsageSummary, Long> {
}
