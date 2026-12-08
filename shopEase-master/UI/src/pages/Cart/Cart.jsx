import { useMemo } from 'react';
import { useDispatch, useSelector } from 'react-redux';
import { Link, useNavigate } from 'react-router-dom';
import { selectCartItems } from '../../store/features/cart';
import { delteItemFromCartAction, updateItemToCartAction } from '../../store/actions/cartAction';
import { NumberInput } from '../../components/NumberInput/NumberInput';
import { isTokenValid } from '../../utils/jwt-helper';
import { formatINR } from '../../utils/format';
import EmptyCart from '../../assets/img/empty_cart.png';

const Cart = () => {
    const cartItems = useSelector(selectCartItems);
    const dispatch = useDispatch();
    const navigate = useNavigate();

    const subtotal = useMemo(() => cartItems.reduce((total, item) => total + Number(item?.price ?? 0) * Number(item?.quantity ?? 0), 0), [cartItems]);
    const hasStockIssue = cartItems.some(item => Number(item?.quantity) > Number(item?.variant?.stockQuantity ?? 0));

    const updateQuantity = (item, quantity) => {
        dispatch(updateItemToCartAction({ variant_id: item?.variant?.id, quantity }));
    };

    const removeItem = item => {
        if (!window.confirm(`Remove ${item?.name ?? 'this item'} from your cart?`)) return;
        dispatch(delteItemFromCartAction({ variantId: item?.variant?.id }));
    };

    if (!cartItems.length) {
        return (
            <main className="mx-auto flex min-h-[60vh] max-w-3xl flex-col items-center justify-center px-4 py-12 text-center">
                <img src={EmptyCart} className="h-52 w-52 object-contain" alt="" />
                <h1 className="mt-3 text-3xl font-bold">Your cart is empty</h1>
                <p className="mt-2 text-gray-600">Explore the collection and add something you love.</p>
                <Link to="/products" className="mt-6 inline-flex min-h-12 items-center rounded-full bg-black px-6 text-white">Continue shopping</Link>
            </main>
        );
    }

    return (
        <main className="mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:px-8">
            <h1 className="text-3xl font-bold">Shopping bag</h1>
            <div className="mt-6 grid gap-8 lg:grid-cols-[1fr_340px]">
                <section className="space-y-4" aria-label="Cart items">
                    {cartItems.map(item => {
                        const stock = Number(item?.variant?.stockQuantity ?? 0);
                        const outOfStock = stock <= 0;
                        const overStock = Number(item.quantity) > stock;
                        return (
                            <article key={item?.variant?.id} className="grid grid-cols-[88px_1fr] gap-4 rounded-xl border p-3 sm:grid-cols-[120px_1fr_auto] sm:gap-5 sm:p-4">
                                <Link to={`/product/${encodeURIComponent(item?.slug ?? item?.productId)}`} className="row-span-2 overflow-hidden rounded-lg bg-gray-50 sm:row-span-1">
                                    {item?.thumbnail ? <img src={item.thumbnail} alt={item?.name ?? 'Product'} className="aspect-[4/5] h-full w-full object-cover" /> : <div className="flex aspect-[4/5] items-center justify-center text-xs text-gray-500">Image unavailable</div>}
                                </Link>
                                <div className="min-w-0">
                                    <Link to={`/product/${encodeURIComponent(item?.slug ?? item?.productId)}`} className="font-semibold hover:underline">{item?.name}</Link>
                                    <p className="mt-1 text-sm text-gray-600">{[item?.variant?.size, item?.variant?.color].filter(Boolean).join(' · ') || 'Standard variant'}</p>
                                    <p className="mt-2 text-sm font-medium">{formatINR(item?.price)}</p>
                                </div>
                                <div className="col-start-2 flex items-center justify-between gap-3 sm:col-start-auto sm:flex-col sm:items-end sm:justify-start">
                                    <NumberInput quantity={item?.quantity} min={1} max={stock} label={`Quantity for ${item?.name ?? 'item'}`} onChangeQuantity={quantity => updateQuantity(item, quantity)} />
                                    <button type="button" onClick={() => removeItem(item)} className="text-sm text-gray-600 underline hover:text-red-700">Remove</button>
                                </div>
                                <div className="col-start-2 text-sm sm:col-start-2" role="status">
                                    {outOfStock ? <span className="text-red-700">Out of stock</span> : overStock ? <span className="text-amber-800">Only {stock} available; reduce quantity to continue.</span> : <span className="text-gray-600">{formatINR(Number(item.price) * Number(item.quantity))} subtotal</span>}
                                </div>
                            </article>
                        );
                    })}
                </section>

                <aside className="h-fit rounded-xl border p-5 sm:p-6">
                    <h2 className="text-xl font-semibold">Order summary</h2>
                    <div className="mt-5 flex justify-between text-gray-600"><span>Items</span><span>{cartItems.reduce((total, item) => total + Number(item.quantity ?? 0), 0)}</span></div>
                    <div className="mt-3 flex justify-between"><span>Subtotal</span><span>{formatINR(subtotal)}</span></div>
                    <div className="mt-3 flex justify-between text-gray-600"><span>Shipping</span><span>Free</span></div>
                    <hr className="my-5" />
                    <div className="flex justify-between text-lg font-semibold"><span>Total</span><span>{formatINR(subtotal)}</span></div>
                    {hasStockIssue && <p role="alert" className="mt-4 text-sm text-red-700">Resolve the stock warnings before checkout.</p>}
                    {isTokenValid() ? (
                        <button type="button" disabled={hasStockIssue} onClick={() => navigate('/checkout')} className="mt-5 h-12 w-full rounded-full bg-black font-medium text-white hover:bg-gray-800 disabled:cursor-not-allowed disabled:opacity-50">Continue to checkout</button>
                    ) : (
                        <Link to="/v1/login" state={{ from: { pathname: '/checkout' } }} className="mt-5 flex h-12 w-full items-center justify-center rounded-full bg-black font-medium text-white hover:bg-gray-800">Sign in to checkout</Link>
                    )}
                    <Link to="/products" className="mt-4 block text-center text-sm underline">Continue shopping</Link>
                </aside>
            </div>
        </main>
    );
};

export default Cart;
