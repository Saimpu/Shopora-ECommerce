import { useEffect, useMemo, useState } from 'react';
import { Link, useLoaderData } from 'react-router-dom';
import { useDispatch, useSelector } from 'react-redux';
import ProductColors from './ProductColors';
import SizeFilter from '../../components/Filters/SizeFilter';
import ProductCard from '../ProductListPage/ProductCard';
import { getAllProducts } from '../../api/fetchProducts';
import { addItemToCartAction } from '../../store/actions/cartAction';
import { formatINR } from '../../utils/format';

const ProductDetails = () => {
    const { product } = useLoaderData();
    const dispatch = useDispatch();
    const cartItems = useSelector(state => state?.cartState?.cart ?? []);
    const categories = useSelector(state => state?.categoryState?.categories ?? []);
    const [image, setImage] = useState(product?.thumbnail);
    const [selectedSize, setSelectedSize] = useState('');
    const [selectedColor, setSelectedColor] = useState('');
    const [similarProducts, setSimilarProducts] = useState([]);
    const [error, setError] = useState('');
    const [notice, setNotice] = useState('');

    const variants = product?.variants ?? [];
    const sizes = useMemo(() => [...new Set(variants.map(variant => variant?.size).filter(Boolean))], [variants]);
    const colors = useMemo(() => [...new Set(variants.map(variant => variant?.color).filter(Boolean))], [variants]);
    const category = categories.find(item => item.id === product?.categoryId);
    const selectedVariant = variants.find(variant =>
        (!sizes.length || variant?.size === selectedSize) &&
        (!colors.length || variant?.color === selectedColor)
    );

    useEffect(() => {
        setImage(product?.thumbnail);
        setSelectedSize('');
        setSelectedColor(colors.length === 1 ? colors[0] : '');
        setError('');
        setNotice('');
    }, [product?.id, product?.thumbnail, colors]);

    useEffect(() => {
        let active = true;
        if (!product?.categoryId) return undefined;
        getAllProducts(product.categoryId, product.categoryTypeId)
            .then(items => {
                if (active) setSimilarProducts(items.filter(item => item.id !== product.id));
            })
            .catch(() => {
                if (active) setSimilarProducts([]);
            });
        return () => { active = false; };
    }, [product?.categoryId, product?.categoryTypeId, product?.id]);

    const addToCart = () => {
        setError('');
        setNotice('');
        if (!variants.length) {
            setError('This product does not have a purchasable variant configured.');
            return;
        }
        if (sizes.length && !selectedSize) {
            setError('Please select a size or storage option.');
            return;
        }
        if (colors.length && !selectedColor) {
            setError('Please select a color.');
            return;
        }
        if (!selectedVariant) {
            setError('That size and color combination is unavailable.');
            return;
        }
        const inCart = cartItems.find(item => item?.variant?.id === selectedVariant.id)?.quantity ?? 0;
        if (Number(selectedVariant.stockQuantity) <= inCart) {
            setError(Number(selectedVariant.stockQuantity) > 0 ? 'Your cart already contains all available stock for this variant.' : 'This variant is out of stock.');
            return;
        }
        dispatch(addItemToCartAction({
            productId: product.id,
            slug: product.slug,
            thumbnail: product.thumbnail,
            name: product.name,
            variant: selectedVariant,
            quantity: 1,
            price: product.price
        }));
        setNotice('Added to your cart.');
    };

    const gallery = [...new Set([product?.thumbnail, ...(product?.productResources ?? []).map(resource => resource?.url)].filter(Boolean))];

    return (
        <main className="mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:px-8">
            <nav aria-label="Breadcrumb" className="mb-5 text-sm text-gray-500">
                <Link to="/" className="hover:underline">Shop</Link>
                {category && <> / <Link to={`/category/${encodeURIComponent(category.code)}`} className="hover:underline">{category.name}</Link></>}
            </nav>
            <div className="grid gap-8 lg:grid-cols-2">
                <section className="grid gap-3 sm:grid-cols-[72px_1fr]">
                    <div className="flex gap-2 overflow-x-auto sm:flex-col">
                        {gallery.map((url, index) => <button key={url} type="button" onClick={() => setImage(url)} aria-label={`Show product image ${index + 1}`} aria-pressed={image === url} className={`h-16 w-16 shrink-0 overflow-hidden rounded border ${image === url ? 'border-black' : 'border-gray-200'}`}><img src={url} alt="" className="h-full w-full object-cover" /></button>)}
                    </div>
                    <div className="overflow-hidden rounded-lg border bg-gray-50">
                        {image ? <img src={image} alt={product?.name ?? 'Product'} className="aspect-[4/5] max-h-[680px] w-full object-cover" /> : <div className="flex aspect-[4/5] items-center justify-center text-gray-500">Image unavailable</div>}
                    </div>
                </section>
                <section>
                    {product?.brand && <p className="text-sm uppercase tracking-wider text-gray-500">{product.brand}</p>}
                    <h1 className="mt-2 text-3xl font-bold">{product?.name}</h1>
                    <p className="mt-3 text-2xl font-semibold">{formatINR(product?.price)}</p>
                    {product?.categoryTypeName && <p className="mt-2 text-sm text-gray-600">{product.categoryTypeName}</p>}
                    {product?.description && <p className="mt-5 leading-7 text-gray-700">{product.description}</p>}

                    {sizes.length > 0 && <div className="mt-6">
                        <p className="mb-2 font-medium">Choose size or storage</p>
                        <SizeFilter sizes={sizes} selectedSize={selectedSize} hidleTitle multi={false} onChange={values => setSelectedSize(values?.[0] ?? '')} />
                    </div>}
                    {colors.length > 0 && <div className="mt-5">
                        <p className="font-medium">Color</p>
                        <ProductColors colors={colors} selectedColor={selectedColor} onChange={setSelectedColor} />
                    </div>}
                    {selectedVariant && <p className="mt-4 text-sm text-gray-600" aria-live="polite">
                        {Number(selectedVariant.stockQuantity) > 0 ? `${selectedVariant.stockQuantity} available` : 'Out of stock'}
                    </p>}
                    <button type="button" onClick={addToCart} disabled={Boolean(selectedVariant && Number(selectedVariant.stockQuantity) <= 0)} className="mt-6 h-12 w-full max-w-md rounded bg-black px-6 font-medium text-white hover:bg-gray-800 disabled:cursor-not-allowed disabled:opacity-50">Add to cart</button>
                    {error && <p role="alert" className="mt-3 text-red-700">{error}</p>}
                    {notice && <p role="status" className="mt-3 text-green-700">{notice}</p>}
                </section>
            </div>

            <section className="mt-14 border-t pt-8">
                <h2 className="text-2xl font-semibold">Product details</h2>
                <p className="mt-3 max-w-3xl whitespace-pre-line leading-7 text-gray-700">{product?.description || 'No additional description provided.'}</p>
            </section>
            <section className="mt-14 border-t pt-8">
                <h2 className="text-2xl font-semibold">Related products</h2>
                {similarProducts.length ? <div className="mt-5 grid grid-cols-1 gap-6 sm:grid-cols-2 lg:grid-cols-4">{similarProducts.slice(0, 8).map(item => <ProductCard key={item.id} {...item} title={item.name} />)}</div> : <p className="mt-3 text-gray-600">No related products available.</p>}
            </section>
        </main>
    );
};

export default ProductDetails;
