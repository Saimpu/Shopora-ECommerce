import React, { useEffect } from 'react';

import {
    ArrayInput,
    BooleanInput,
    Create,
    ImageField,
    ImageInput,
    NumberInput,
    ReferenceInput,
    required,
    SelectInput,
    SimpleForm,
    SimpleFormIterator,
    TextInput,
    useGetList
} from 'react-admin';

import { useWatch, useFormContext } from 'react-hook-form';

import CategoryTypeInput from './Category/CategoryTypeInput';
import { colorSelector } from '../../components/Filters/ColorsFilter';

// Category-specific sizes

export const sizeSelector = ["S", "M", "L", "XL", "XXL"];

export const categorySizes = {

    clothing: ["XS", "S", "M", "L", "XL", "XXL"],

    footwear: ["5", "6", "7", "8", "9", "10", "11", "12"],

    electronics: ["Not Applicable"]

};

// Dynamic product variants

export const ProductVariants = () => {

    const categoryId = useWatch({
        name: 'categoryId'
    });

    const { getValues, setValue } = useFormContext();

    const { data: categories = [] } = useGetList('category', {
        pagination: { page: 1, perPage: 100 },
        sort: { field: 'id', order: 'ASC' },
        filter: {}
    });

    const selectedCategory = categories.find(
        category => String(category.id) === String(categoryId)
    );

    const categoryName = selectedCategory?.name
        ?.trim()
        .toLowerCase();

    const sizes = categorySizes[categoryName] || [];

    // Remove incompatible sizes when category changes

    useEffect(() => {

        if (!categoryName) return;

        const allowedSizes = categorySizes[categoryName] || [];

        const variants = getValues('variants') || [];

        variants.forEach((variant, index) => {

            if (variant.size && !allowedSizes.includes(variant.size)) {

                setValue(
                    `variants.${index}.size`,
                    '',
                    {
                        shouldDirty: true,
                        shouldValidate: true
                    }
                );

            }

        });

    }, [categoryName, getValues, setValue]);

    return (

        <ArrayInput source="variants">

            <SimpleFormIterator inline>

                <SelectInput
                    source="color"
                    choices={Object.keys(colorSelector)}
                    resettable
                />

                <SelectInput
                    source="size"
                    label={categoryName === 'footwear'
                        ? 'Size (UK)'
                        : 'Size'}
                    choices={sizes.map(size => ({
                        id: size,
                        name: size
                    }))}
                    disabled={!categoryName}
                    validate={[required()]}
                />

                <NumberInput
                    source="stockQuantity"
                    min={0}
                    validate={[required()]}
                />

            </SimpleFormIterator>

        </ArrayInput>

    );

};

const CreateProduct = () => {

    return (

        <Create>

            <SimpleForm>

                <TextInput
                    source="name"
                    validate={[required()]}
                />

                <TextInput
                    source="slug"
                    validate={[required()]}
                />

                <TextInput
                    source="description"
                    multiline
                    validate={[required()]}
                />

                <NumberInput
                    source="price"
                    label="Price (INR)"
                    min={0}
                    validate={[required()]}
                />

                <TextInput
                    source="brand"
                    validate={[required()]}
                />

                {/* Category fields */}

                <ReferenceInput
                    source="categoryId"
                    reference="category"
                />

                <CategoryTypeInput />

                {/* Primary product image */}

                <ImageInput
                    source="thumbnail"
                    label="Primary product image"
                    accept="image/*"
                    maxSize={5242880}
                    validate={[required()]}
                >

                    <ImageField
                        source="src"
                        title="title"
                    />

                </ImageInput>

                {/* Dynamic variants */}

                <ProductVariants />

                {/* Product resources */}

                <ArrayInput source="productResources">

                    <SimpleFormIterator inline>

                        <TextInput
                            source="name"
                            validate={[required()]}
                        />

                        <ImageInput
                            source="url"
                            label="Product Image"
                            accept="image/*"
                            maxSize={5242880}
                        >

                            <ImageField
                                source="src"
                                title="title"
                            />

                        </ImageInput>

                        <SelectInput
                            source="type"
                            choices={["image"]}
                        />

                        <BooleanInput source="isPrimary" />

                    </SimpleFormIterator>

                </ArrayInput>

                <BooleanInput source="newArrival" />

            </SimpleForm>

        </Create>

    );

};

export default CreateProduct;