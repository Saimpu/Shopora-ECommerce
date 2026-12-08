import { useEffect, useMemo, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useDispatch, useSelector } from 'react-redux';
import { getAllProducts } from '../../api/fetchProducts';
import { setLoading } from '../../store/features/common';
import ProductCard from './ProductCard';
import { formatApiError } from '../../utils/format';
import ProductSkeleton from './ProductSkeleton';

const ProductListPage = ({ categoryType }) => {
    const categories = useSelector(state => state?.categoryState?.categories ?? []);
    const dispatch = useDispatch();
    const [searchParams] = useSearchParams();
    const [products, setProducts] = useState([]);
    const [selectedTypeId, setSelectedTypeId] = useState('');
    const [maxPrice, setMaxPrice] = useState('');
    const [sortBy, setSortBy] = useState('featured');
    const [error, setError] = useState('');
    const [isLoading, setIsLoading] = useState(true);

    const category = useMemo(() => categories.find(item =>
        item?.code?.toLowerCase() === categoryType?.toLowerCase() || item?.id === categoryType
    ), [categories, categoryType]);
    const searchTerm = (searchParams.get('q') ?? '').trim().toLowerCase();
    const categoryTypes = category?.categoryTypes ?? [];

    useEffect(() => {
        setSelectedTypeId('');
    }, [category?.id]);

    useEffect(() => {
        let active = true;
        const loadProducts = async () => {
            setIsLoading(true);
            setError('');
            dispatch(setLoading(true));
            try {
                const result = await getAllProducts(category?.id, selectedTypeId || undefined);
                if (active) setProducts(result);
            } catch (requestError) {
                if (active) setError(formatApiError(requestError, 'Products could not be loaded.'));
            } finally {
                if (active) setIsLoading(false);
                dispatch(setLoading(false));
            }
        };
        loadProducts();
        return () => { active = false; };
    }, [category?.id, dispatch, selectedTypeId]);

    const visibleProducts = useMemo(() => {
        const filtered = products.filter(product => {
            const matchesSearch = !searchTerm || [product.name, product.brand, product.description, product.categoryName, product.categoryTypeName]
                .some(value => value?.toLowerCase().includes(searchTerm));
            const matchesPrice = !maxPrice || Number(product.price) <= Number(maxPrice);
            return matchesSearch && matchesPrice;
        });
        if (sortBy === 'price-asc') return [...filtered].sort((a, b) => Number(a.price) - Number(b.price));
        if (sortBy === 'price-desc') return [...filtered].sort((a, b) => Number(b.price) - Number(a.price));
        if (sortBy === 'name') return [...filtered].sort((a, b) => (a.name ?? '').localeCompare(b.name ?? ''));
        if (sortBy === 'newest') return [...filtered].filter(item => item.newArrival || item.isNewArrival);
        return filtered;
    }, [maxPrice, products, searchTerm, sortBy]);

    return (
        <main className="mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:px-8">
            <div className="flex flex-col gap-4 border-b pb-5 sm:flex-row sm:items-end sm:justify-between">
                <div>
                    <p className="text-sm uppercase tracking-wide text-gray-500">ShopEase collection</p>
                    <h1 className="mt-1 text-3xl font-bold">{category?.name ?? (searchTerm ? `Search results for “${searchParams.get('q')}”` : 'All products')}</h1>
                    {category?.description && <p className="mt-2 text-gray-600">{category.description}</p>}
                </div>
                <label className="flex items-center gap-2 text-sm">Sort by
                    <select value={sortBy} onChange={event => setSortBy(event.target.value)} className="h-10 rounded border border-gray-300 px-2">
                        <option value="featured">Featured</option>
                        <option value="newest">New arrivals</option>
                        <option value="price-asc">Price: low to high</option>
                        <option value="price-desc">Price: high to low</option>
                        <option value="name">Name</option>
                    </select>
                </label>
            </div>

            <div className="grid gap-8 py-6 lg:grid-cols-[240px_1fr]">
                <aside className="h-fit rounded-lg border p-4">
                    <h2 className="font-semibold">Filter products</h2>
                    {categoryTypes.length > 0 && (
                        <label className="mt-4 block text-sm">Category type
                            <select value={selectedTypeId} onChange={event => setSelectedTypeId(event.target.value)} className="mt-1 h-10 w-full rounded border border-gray-300 px-2">
                                <option value="">All types</option>
                                {categoryTypes.map(type => <option key={type.id} value={type.id}>{type.name}</option>)}
                            </select>
                        </label>
                    )}
                    <label className="mt-4 block text-sm">Maximum price
                        <input type="number" min="0" step="1" value={maxPrice} onChange={event => setMaxPrice(event.target.value)} placeholder="No limit" className="mt-1 h-10 w-full rounded border border-gray-300 px-2" />
                    </label>
                    <p className="mt-4 text-xs text-gray-500">Prices shown in INR.</p>
                </aside>

                <section aria-live="polite">
                    {error && <p role="alert" className="rounded border border-red-200 bg-red-50 p-4 text-red-700">{error}</p>}
                    {isLoading ? <ProductSkeleton /> : (
                        visibleProducts.length ? (
                            <div className="grid grid-cols-1 gap-6 sm:grid-cols-2 xl:grid-cols-3">
                                {visibleProducts.map(product => <ProductCard key={product.id} {...product} title={product.name} />)}
                            </div>
                        ) : !error ? (
                            <div className="rounded-lg border border-dashed p-10 text-center">
                                <h2 className="text-lg font-semibold">No products found</h2>
                                <p className="mt-2 text-gray-600">Try changing your search or filters.</p>
                            </div>
                        ) : null
                    )}
                </section>
            </div>
        </main>
    );
};

export default ProductListPage;
