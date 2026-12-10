import React from 'react';

import {
    ArrayInput,
    BooleanInput,
    Edit,
    ImageField,
    ImageInput,
    ReferenceInput,
    required,
    SelectInput,
    SimpleForm,
    SimpleFormIterator,
    TextInput,
    NumberInput
} from 'react-admin';

import { ProductVariants } from './CreateProduct';
import CategoryTypeInput from './Category/CategoryTypeInput';

const EditProduct = () => {
    return (
        <Edit>
            <SimpleForm>

                <TextInput label="Name" source="name"/>

                <TextInput
                    label="Description"
                    source="description"
                    multiline
                />

                <NumberInput
                    label="Price (INR)"
                    source="price"
                    min={0}
                />

                <TextInput label="Brand" source="brand"/>

                <TextInput label="Slug" source="slug"/>

                {/* Category fields */}

                <ReferenceInput
                    source="categoryId"
                    reference="category"
                />

                <CategoryTypeInput />

                {/* Product thumbnail */}

                <ImageField
                    source="thumbnail"
                    src="thumbnail"
                />

                <ImageInput
                    source="thumbnail"
                    label="Select Thumbnail"
                    accept="image/*"
                    maxSize={5242880}
                >
                    <ImageField
                        source="src"
                        title="title"
                    />
                </ImageInput>

                {/* Dynamic product variants */}

                <ProductVariants />

                {/* Product resources */}

                <ArrayInput source="productResources">

                    <SimpleFormIterator inline>

                        <TextInput
                            source="name"
                            validate={[required()]}
                        />

                        <ImageField
                            source="url"
                            src="url"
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

                        <BooleanInput source="isPrimary"/>

                    </SimpleFormIterator>

                </ArrayInput>

            </SimpleForm>
        </Edit>
    );
};

export default EditProduct;