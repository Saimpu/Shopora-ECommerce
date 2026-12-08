import { ArrayInput, Create, required, SimpleForm, SimpleFormIterator, TextInput } from 'react-admin';

const CategoryCreate = () => (
    <Create>
        <SimpleForm>
            <TextInput source="name" validate={[required()]} fullWidth />
            <TextInput source="code" validate={[required()]} fullWidth />
            <TextInput source="description" validate={[required()]} fullWidth multiline />
            <ArrayInput source="categoryTypes" label="Category types">
                <SimpleFormIterator inline>
                    <TextInput source="name" validate={[required()]} />
                    <TextInput source="code" validate={[required()]} />
                    <TextInput source="description" />
                </SimpleFormIterator>
            </ArrayInput>
        </SimpleForm>
    </Create>
);

export default CategoryCreate;
