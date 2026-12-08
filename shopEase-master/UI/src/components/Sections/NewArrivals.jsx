import { useEffect, useState } from 'react';
import SectionHeading from './SectionsHeading/SectionHeading';
import ProductCard from '../../pages/ProductListPage/ProductCard';
import { getAllProducts } from '../../api/fetchProducts';
import { formatApiError } from '../../utils/format';

const NewArrivals = () => {
    const [products, setProducts] = useState([]);
    const [error, setError] = useState('');

    useEffect(() => {
        let active = true;
        getAllProducts()
            .then(items => {
                if (active) setProducts(items.filter(item => item.newArrival || item.isNewArrival).slice(0, 8));
            })
            .catch(requestError => {
                if (active) setError(formatApiError(requestError, 'New arrivals could not be loaded.'));
            });
        return () => { active = false; };
    }, []);

    return (
        <section className="mx-auto max-w-7xl px-4 py-10 sm:px-6 lg:px-8" aria-labelledby="new-arrivals-heading">
            <SectionHeading title="New arrivals" id="new-arrivals-heading" />
            {error ? <p role="status" className="mt-4 text-sm text-gray-600">{error}</p> : products.length ? (
                <div className="mt-5 grid grid-cols-1 gap-6 sm:grid-cols-2 lg:grid-cols-4">
                    {products.map(product => <ProductCard key={product.id} {...product} title={product.name} />)}
                </div>
            ) : (
                <p className="mt-4 text-gray-600">New arrivals will appear here when products are marked as new.</p>
            )}
        </section>
    );
};

export default NewArrivals;
