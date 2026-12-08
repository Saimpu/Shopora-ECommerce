package com.thecodereveal.shopease.services;

import com.thecodereveal.shopease.dto.CategoryDto;
import com.thecodereveal.shopease.dto.CategoryTypeDto;
import com.thecodereveal.shopease.entities.Category;
import com.thecodereveal.shopease.entities.CategoryType;
import com.thecodereveal.shopease.exceptions.ResourceNotFoundEx;
import com.thecodereveal.shopease.repositories.CategoryRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class CategoryService {

    @Autowired
    private CategoryRepository categoryRepository;

    // Get category by ID
    public Category getCategory(UUID categoryId) {

        return categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundEx(
                        "Category not found with ID: " + categoryId
                ));
    }

    // Get all categories
    public List<Category> getAllCategory() {

        return categoryRepository.findAll();
    }

    // Create category
    @Transactional
    public Category createCategory(CategoryDto categoryDto) {

        Category category = Category.builder()
                .name(categoryDto.getName())
                .code(categoryDto.getCode())
                .description(categoryDto.getDescription())
                .categoryTypes(new ArrayList<>())
                .build();

        if (categoryDto.getCategoryTypes() != null) {

            for (CategoryTypeDto dto : categoryDto.getCategoryTypes()) {

                CategoryType categoryType =
                        createCategoryType(dto, category);

                category.getCategoryTypes().add(categoryType);
            }
        }

        return categoryRepository.save(category);
    }

    // Create category type
    private CategoryType createCategoryType(
            CategoryTypeDto dto, Category category) {

        CategoryType categoryType = new CategoryType();

        categoryType.setName(dto.getName());
        categoryType.setCode(dto.getCode());
        categoryType.setDescription(dto.getDescription());
        categoryType.setCategory(category);

        return categoryType;
    }

    // Update category
    @Transactional
    public Category updateCategory(
            CategoryDto categoryDto, UUID categoryId) {

        Category category = getCategory(categoryId);

        if (categoryDto.getName() != null) {
            category.setName(categoryDto.getName());
        }

        if (categoryDto.getCode() != null) {
            category.setCode(categoryDto.getCode());
        }

        if (categoryDto.getDescription() != null) {
            category.setDescription(categoryDto.getDescription());
        }

        // Preserve existing category types
        if (categoryDto.getCategoryTypes() != null) {

            if (category.getCategoryTypes() == null) {
                category.setCategoryTypes(new ArrayList<>());
            }

            for (CategoryTypeDto dto : categoryDto.getCategoryTypes()) {

                if (dto.getId() != null) {

                    CategoryType existingType =
                            category.getCategoryTypes()
                                    .stream()
                                    .filter(type ->
                                            dto.getId().equals(type.getId()))
                                    .findFirst()
                                    .orElseThrow(() ->
                                            new ResourceNotFoundEx(
                                                    "Category type not found: "
                                                            + dto.getId()
                                            ));

                    if (dto.getName() != null) {
                        existingType.setName(dto.getName());
                    }

                    if (dto.getCode() != null) {
                        existingType.setCode(dto.getCode());
                    }

                    if (dto.getDescription() != null) {
                        existingType.setDescription(dto.getDescription());
                    }

                } else {

                    CategoryType newType =
                            createCategoryType(dto, category);

                    category.getCategoryTypes().add(newType);
                }
            }
        }

        return categoryRepository.save(category);
    }

    // Delete category
    @Transactional
    public void deleteCategory(UUID categoryId) {

        Category category = getCategory(categoryId);

        categoryRepository.delete(category);
    }
}