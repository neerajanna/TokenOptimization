package com.tokenplatform.tokenanalyzer.repository;

import com.tokenplatform.tokenanalyzer.entity.TokenizerModel;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface TokenizerModelRepository extends JpaRepository<TokenizerModel, Integer> {
    Optional<TokenizerModel> findByModelKey(String modelKey);
    List<TokenizerModel> findByIsActiveTrue();
}
