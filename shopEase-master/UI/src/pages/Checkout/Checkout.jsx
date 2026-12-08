import { useEffect, useMemo, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useDispatch, useSelector } from 'react-redux';
import { selectCartItems } from '../../store/features/cart';
import { fetchUserDetails } from '../../api/userInfo';
import { placeOrderAPI } from '../../api/order';
import { setLoading } from '../../store/features/common';
import { clearCart } from '../../store/actions/cartAction';
import { createOrderRequest } from '../../utils/order-util';
import { formatINR, formatApiError } from '../../utils/format';
import PaymentPage from '../PaymentPage/PaymentPage';

const stripeEnabled = Boolean(import.meta.env.VITE_STRIPE_PUBLIC_KEY);

const Checkout = () => {
    const cartItems = useSelector(selectCartItems);
    const dispatch = useDispatch();
    const navigate = useNavigate();
    const [userInfo, setUserInfo] = useState({});
    const [addressId, setAddressId] = useState('');
    const [paymentMethod, setPaymentMethod] = useState('CARD');
    const [error, setError] = useState('');
    const [isLoadingUser, setIsLoadingUser] = useState(true);
    const [isSubmitting, setIsSubmitting] = useState(false);
    const [cardOrder, setCardOrder] = useState(null);
    const [submissionUncertain, setSubmissionUncertain] = useState(false);

    const addresses = userInfo?.addressList ?? [];
    const subtotal = useMemo(() => cartItems.reduce((total, item) => total + Number(item?.price ?? 0) * Number(item?.quantity ?? 0), 0), [cartItems]);
    const hasStockIssue = cartItems.some(item => Number(item?.quantity) > Number(item?.variant?.stockQuantity ?? 0) || Number(item?.variant?.stockQuantity ?? 0) <= 0);

    useEffect(() => {
        let active = true;
        fetchUserDetails()
            .then(profile => {
                if (!active) return;
                setUserInfo(profile ?? {});
                setAddressId(profile?.addressList?.[0]?.id ?? '');
            })
            .catch(requestError => {
                if (active) setError(formatApiError(requestError, 'Your delivery details could not be loaded.'));
            })
            .finally(() => { if (active) setIsLoadingUser(false); });
        return () => { active = false; };
    }, []);

    const handleCODOrder = async () => {
        if (isSubmitting || submissionUncertain || !addressId || !cartItems.length || hasStockIssue) return;
        setError('');
        setIsSubmitting(true);
        dispatch(setLoading(true));
        try {
            const response = await placeOrderAPI(createOrderRequest(cartItems, userInfo?.id, addressId, 'COD'));
            if (!response?.orderId) throw new Error('The server did not return an order reference.');
            dispatch(clearCart());
            navigate('/orderConfirmed?orderId=' + encodeURIComponent(response.orderId), { replace: true });
        } catch (requestError) {
            setError(formatApiError(requestError, 'Unable to place the order.'));
            if (!requestError?.response || requestError?.response?.status >= 500) setSubmissionUncertain(true);
        } finally {
            setIsSubmitting(false);
            dispatch(setLoading(false));
        }
    };

    const createCardOrder = async () => {
        if (isSubmitting || submissionUncertain || cardOrder || !stripeEnabled || !addressId || !cartItems.length || hasStockIssue) return;
        setError('');
        setIsSubmitting(true);
        dispatch(setLoading(true));
        try {
            const response = await placeOrderAPI(createOrderRequest(cartItems, userInfo?.id, addressId, 'CARD'));
            if (!response?.orderId) throw new Error('The server did not return an order reference.');
            const clientSecret = response?.credentials?.client_secret;
            setCardOrder({ orderId: response.orderId, clientSecret });
            if (!clientSecret) {
                setSubmissionUncertain(true);
                setError('The order was created, but the backend did not return a payment session. Check My Orders before trying again.');
            }
        } catch (requestError) {
            setError(formatApiError(requestError, 'Unable to start card payment.'));
            if (!requestError?.response || requestError?.response?.status >= 500) setSubmissionUncertain(true);
        } finally {
            setIsSubmitting(false);
            dispatch(setLoading(false));
        }
    };

    if (!cartItems.length) {
        return <main className="mx-auto max-w-3xl px-4 py-16 text-center"><h1 className="text-2xl font-bold">Your cart is empty</h1><Link to="/products" className="mt-5 inline-block underline">Continue shopping</Link></main>;
    }

    return (
        <main className="mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:px-8">
            <h1 className="text-3xl font-bold">Checkout</h1>
            <div className="mt-6 grid gap-8 lg:grid-cols-[1fr_340px]">
                <div className="space-y-7">
                    <section className="rounded-xl border p-4 sm:p-6" aria-labelledby="delivery-heading">
                        <h2 id="delivery-heading" className="text-xl font-semibold">Delivery address</h2>
                        {isLoadingUser ? <p role="status" className="mt-3 text-gray-600">Loading your addresses…</p> : addresses.length ? (
                            <fieldset className="mt-4 grid gap-3 sm:grid-cols-2">
                                <legend className="sr-only">Choose a delivery address</legend>
                                {addresses.map(address => <label key={address.id} className={`flex cursor-pointer gap-3 rounded-lg border p-4 ${addressId === address.id ? 'border-black bg-gray-50' : 'border-gray-200'}`}>
                                    <input type="radio" name="deliveryAddress" checked={addressId === address.id} disabled={isSubmitting || Boolean(cardOrder)} onChange={() => setAddressId(address.id)} />
                                    <span className="text-sm leading-6"><strong className="block">{address.name}</strong>{address.street}<br />{address.city}, {address.state} {address.zipCode}<br />{address.phoneNumber}</span>
                                </label>)}
                            </fieldset>
                        ) : <div className="mt-4 rounded-lg bg-gray-50 p-4"><p>No delivery address is saved yet.</p><Link to="/account-details/profile" className="mt-2 inline-block underline">Add an address</Link></div>}
                    </section>

                    <section className="rounded-xl border p-4 sm:p-6" aria-labelledby="payment-heading">
                        <h2 id="payment-heading" className="text-xl font-semibold">Payment method</h2>
                        {!cardOrder && (
                            <fieldset className="mt-4 grid gap-3 sm:grid-cols-2">
                                <legend className="sr-only">Choose a payment method</legend>
                                <label className={`flex cursor-pointer gap-3 rounded-lg border p-4 ${paymentMethod === 'CARD' ? 'border-black bg-gray-50' : 'border-gray-200'}`}>
                                    <input type="radio" name="paymentMethod" checked={paymentMethod === 'CARD'} disabled={isSubmitting || !stripeEnabled} onChange={() => setPaymentMethod('CARD')} />
                                    <span><strong className="block">Online payment</strong><span className="text-sm text-gray-600">{stripeEnabled ? 'Choose card, UPI, or another method offered securely by Stripe' : 'Stripe publishable key is not configured'}</span></span>
                                </label>
                                <label className={`flex cursor-pointer gap-3 rounded-lg border p-4 ${paymentMethod === 'COD' ? 'border-black bg-gray-50' : 'border-gray-200'}`}>
                                    <input type="radio" name="paymentMethod" checked={paymentMethod === 'COD'} disabled={isSubmitting} onChange={() => setPaymentMethod('COD')} />
                                    <span><strong className="block">Cash on delivery</strong><span className="text-sm text-gray-600">Pay when your order arrives</span></span>
                                </label>
                            </fieldset>
                        )}

                        {cardOrder?.clientSecret ? (
                            <div>
                                <p className="mt-4 text-sm text-gray-600">Order reference: <span className="font-medium text-gray-900">{cardOrder.orderId}</span></p>
                                <PaymentPage clientSecret={cardOrder.clientSecret} />
                            </div>
                        ) : paymentMethod === 'CARD' && !cardOrder ? (
                            <button type="button" onClick={createCardOrder} disabled={isSubmitting || submissionUncertain || !stripeEnabled || !addressId || isLoadingUser || hasStockIssue} className="mt-5 h-12 w-full rounded-full bg-black font-medium text-white hover:bg-gray-800 disabled:cursor-not-allowed disabled:opacity-50">
                                {isSubmitting ? 'Starting secure payment…' : 'Continue to secure payment'}
                            </button>
                        ) : paymentMethod === 'COD' ? (
                            <button type="button" onClick={handleCODOrder} disabled={isSubmitting || submissionUncertain || !addressId || isLoadingUser || hasStockIssue} className="mt-5 h-12 w-full rounded-full bg-black font-medium text-white hover:bg-gray-800 disabled:cursor-not-allowed disabled:opacity-50">
                                {isSubmitting ? 'Placing order…' : 'Place cash on delivery order'}
                            </button>
                        ) : null}
                        {hasStockIssue && <p role="alert" className="mt-4 text-sm text-red-700">One or more items exceed the available stock. Update the cart before checkout.</p>}
                        {error && <p role="alert" className="mt-4 rounded bg-red-50 p-3 text-sm text-red-700">{error}</p>}
                        {submissionUncertain && <div className="mt-4 rounded border border-amber-200 bg-amber-50 p-4 text-sm text-amber-900"><p>ShopEase could not confirm whether the order request completed. Check your orders before attempting another payment.</p><Link to="/account-details/orders" className="mt-2 inline-block underline">Check My Orders</Link></div>}
                    </section>
                </div>

                <aside className="h-fit rounded-xl border p-5 sm:p-6">
                    <h2 className="text-xl font-semibold">Order summary</h2>
                    <ul className="mt-4 space-y-3 text-sm">
                        {cartItems.map(item => <li key={item.variant?.id} className="flex justify-between gap-3"><span className="line-clamp-2">{item.name} × {item.quantity}</span><span className="shrink-0">{formatINR(Number(item.price) * Number(item.quantity))}</span></li>)}
                    </ul>
                    <hr className="my-5" />
                    <div className="flex justify-between font-semibold"><span>Estimated subtotal</span><span>{formatINR(subtotal)}</span></div>
                    <p className="mt-3 text-xs leading-5 text-gray-500">The backend recalculates the total and available stock when creating the order.</p>
                </aside>
            </div>
        </main>
    );
};

export default Checkout;
