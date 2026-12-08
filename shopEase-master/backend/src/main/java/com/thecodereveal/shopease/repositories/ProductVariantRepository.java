package com.thecodereveal.shopease.repositories;

import com.thecodereveal.shopease.entities.ProductVariant;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface ProductVariantRepository
        extends JpaRepository<ProductVariant, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT v FROM ProductVariant v
            WHERE v.id = :variantId
            AND v.product.id = :productId
            """)
    Optional<ProductVariant> findVariantForUpdate(
            @Param("variantId") UUID variantId,
            @Param("productId") UUID productId
    );
}