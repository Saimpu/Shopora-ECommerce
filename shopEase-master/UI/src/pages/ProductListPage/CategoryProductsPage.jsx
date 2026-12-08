import { useParams } from 'react-router-dom';
import ProductListPage from './ProductListPage';

const CategoryProductsPage = () => {
    const { categoryType } = useParams();
    return <ProductListPage categoryType={categoryType} />;
};

export default CategoryProductsPage;
