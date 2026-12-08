import React from 'react'
import { ArrayInput, BooleanInput, Create, ImageField, ImageInput, NumberInput, ReferenceInput, required, SelectField, SelectInput, SimpleForm, SimpleFormIterator, TextInput } from 'react-admin'
import CategoryTypeInput from './Category/CategoryTypeInput';
import { colorSelector } from '../../components/Filters/ColorsFilter';

export const sizeSelector =["S","M","L","XL","XXL"]

const CreateProduct = () => {
  return (
    <Create>
        <SimpleForm>
            <TextInput source='name' validate={[required()]}/>
            <TextInput source='slug' validate={[required()]}/>
            <TextInput source='description' validate={[required()]}/>
            <NumberInput source='price' label='Price (INR)' min={0} validate={[required()]}/>
            <TextInput source='brand' validate={[required()]}/>
            {/* Refer category fields */}
            <ReferenceInput source='categoryId' reference='category'/>
            <CategoryTypeInput />

            <ImageInput source='thumbnail' label={'Primary product image'} accept='image/*' maxSize={5242880} validate={[required()]}>
            <ImageField source="src" title="title" />
            </ImageInput>

            <ArrayInput source='variants'>
              <SimpleFormIterator inline>
                <SelectInput source='color' choices={Object.keys(colorSelector)} resettable/>
                <SelectInput source='size' choices={sizeSelector}/>
                <NumberInput source='stockQuantity' min={0} validate={[required()]}/>
              </SimpleFormIterator>
            </ArrayInput>

            <ArrayInput source='productResources'>
              <SimpleFormIterator inline>
              <TextInput source='name' validate={[required()]}/>
              <ImageInput source='url' label={'Product Image'} accept='image/*' maxSize={5242880}>
              <ImageField source="src" title="title" />
              </ImageInput>
              <SelectInput source='type' choices={["image"]}/>
              <BooleanInput source='isPrimary'/>
              </SimpleFormIterator>
            </ArrayInput>
            
            <BooleanInput source='newArrival'/>
        </SimpleForm>
    </Create>
  )
}

export default CreateProduct
