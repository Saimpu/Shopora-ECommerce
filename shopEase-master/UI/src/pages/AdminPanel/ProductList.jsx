import { Datagrid, ImageField, List, TextField } from 'react-admin';

const ProductList = () => (
    <List>
        <Datagrid rowClick="edit">
            <TextField source="id" />
            <ImageField source="thumbnail" />
            <TextField source="name" />
            <TextField source="brand" />
            <TextField source="description" />
            <TextField source="price" />
            <TextField source="slug" />
        </Datagrid>
    </List>
);

export default ProductList;
