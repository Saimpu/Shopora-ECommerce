package com.thecodereveal.shopease.mapper;

import com.thecodereveal.shopease.dto.ProductDto;
import com.thecodereveal.shopease.dto.ProductResourceDto;
import com.thecodereveal.shopease.dto.ProductVariantDto;
import com.thecodereveal.shopease.entities.*;
import com.thecodereveal.shopease.exceptions.ResourceNotFoundEx;
import com.thecodereveal.shopease.services.CategoryService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
public class ProductMapper {

    @Autowired
    private CategoryService categoryService;

    // Convert DTO to Product entity
    public Product mapToProductEntity(ProductDto productDto) {

        Product product = new Product();

        if (productDto.getId() != null) {
            product.setId(productDto.getId());
        }

        product.setName(productDto.getName());
        product.setDescription(productDto.getDescription());
        product.setBrand(productDto.getBrand());
        product.setNewArrival(productDto.isNewArrival());
        product.setPrice(productDto.getPrice());
        product.setRating(productDto.getRating());
        product.setSlug(productDto.getSlug());

        // Find category
        Category category =
                categoryService.getCategory(productDto.getCategoryId());

        product.setCategory(category);

        // Find category type
        UUID categoryTypeId = productDto.getCategoryTypeId();

        CategoryType categoryType = category.getCategoryTypes()
                .stream()
                .filter(type -> type.getId().equals(categoryTypeId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundEx(
                        "Category type not found: " + categoryTypeId
                ));

        product.setCategoryType(categoryType);

        // Map product variants
        product.setProductVariants(
                mapToProductVariant(
                        productDto.getVariants(), product
                )
        );

        // Map product resources
        product.setResources(
                mapToProductResources(
                        productDto.getProductResources(), product
                )
        );

        return product;
    }

    // Convert resource DTOs to entities
    private List<Resources> mapToProductResources(
            List<ProductResourceDto> productResources,
            Product product) {

        if (productResources == null) {
            return new ArrayList<>();
        }

        return productResources.stream().map(dto -> {

            Resources resource = new Resources();

            if (dto.getId() != null) {
                resource.setId(dto.getId());
            }

            resource.setName(dto.getName());
            resource.setType(dto.getType());
            resource.setUrl(dto.getUrl());
            resource.setIsPrimary(
                    Boolean.TRUE.equals(dto.getIsPrimary())
            );
            resource.setProduct(product);

            return resource;

        }).collect(Collectors.toList());
    }

    // Convert variant DTOs to entities
    private List<ProductVariant> mapToProductVariant(
            List<ProductVariantDto> variantDtos,
            Product product) {

        if (variantDtos == null) {
            return new ArrayList<>();
        }

        return variantDtos.stream().map(dto -> {

            ProductVariant variant = new ProductVariant();

            if (dto.getId() != null) {
                variant.setId(dto.getId());
            }

            variant.setColor(dto.getColor());
            variant.setSize(dto.getSize());
            variant.setStockQuantity(dto.getStockQuantity());
            variant.setProduct(product);

            return variant;

        }).collect(Collectors.toList());
    }

    // Convert product list to DTO list
    public List<ProductDto> getProductDtos(
            List<Product> products) {

        return products.stream()
                .map(this::mapProductToDto)
                .toList();
    }

    // Convert Product entity to DTO
    public ProductDto mapProductToDto(Product product) {

        return ProductDto.builder()
                .id(product.getId())
                .name(product.getName())
                .brand(product.getBrand())
                .description(product.getDescription())
                .price(product.getPrice())
                .rating(product.getRating())
                .slug(product.getSlug())
                .isNewArrival(product.isNewArrival())

                .categoryId(product.getCategory().getId())
                .categoryName(product.getCategory().getName())

                .categoryTypeId(product.getCategoryType().getId())
                .categoryTypeName(product.getCategoryType().getName())

                .thumbnail(getProductThumbnail(
                        product.getResources()
                ))
                .build();
    }

    // Safely retrieve primary image
    private String getProductThumbnail(
            List<Resources> resources) {

        if (resources == null || resources.isEmpty()) {
            return null;
        }

        return resources.stream()
                .filter(resource ->
                        Boolean.TRUE.equals(resource.getIsPrimary()))
                .map(Resources::getUrl)
                .findFirst()
                .orElseGet(() -> resources.get(0).getUrl());
    }

    // Convert variant entities to DTOs
    public List<ProductVariantDto> mapProductVariantListToDto(
            List<ProductVariant> productVariants) {

        if (productVariants == null) {
            return List.of();
        }

        return productVariants.stream()
                .map(this::mapProductVariantDto)
                .toList();
    }

    private ProductVariantDto mapProductVariantDto(
            ProductVariant variant) {

        return ProductVariantDto.builder()
                .id(variant.getId())
                .color(variant.getColor())
                .size(variant.getSize())
                .stockQuantity(variant.getStockQuantity())
                .build();
    }

    // Convert resource entities to DTOs
    public List<ProductResourceDto> mapProductResourcesListDto(
            List<Resources> resources) {

        if (resources == null) {
            return List.of();
        }

        return resources.stream()
                .map(this::mapResourceToDto)
                .toList();
    }

    private ProductResourceDto mapResourceToDto(
            Resources resource) {

        return ProductResourceDto.builder()
                .id(resource.getId())
                .name(resource.getName())
                .url(resource.getUrl())
                .type(resource.getType())
                .isPrimary(resource.getIsPrimary())
                .build();
    }
}