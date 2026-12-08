import { useEffect, useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { fetchOrdersAPI } from '../../api/order';
import { formatINR, formatApiError } from '../../utils/format';

const OrderConfirmed = () => {
    const location = useLocation();
    const orderId = new URLSearchParams(location.search).get('orderId');
    const [order, setOrder] = useState(null);
    const [error, setError] = useState('');
    const [isLoading, setIsLoading] = useState(true);

    useEffect(() => {
        let active = true;
        if (!orderId) {
            setError('An order reference is not available.');
            setIsLoading(false);
            return undefined;
        }
        fetchOrdersAPI()
            .then(orders => {
                if (!active) return;
                const matchingOrder = (orders ?? []).find(item => String(item.id) === String(orderId));
                if (matchingOrder) setOrder(matchingOrder);
                else setError('ShopEase could not verify this order for your account. Open My Orders to check your recent orders.');
            })
            .catch(requestError => {
                if (active) setError(formatApiError(requestError, 'We could not verify this order. Check My Orders before placing it again.'));
            })
            .finally(() => { if (active) setIsLoading(false); });
        return () => { active = false; };
    }, [orderId]);

    const isCod = order?.paymentMethod === 'COD';
    const isCancelled = order?.orderStatus === 'CANCELLED';
    const isPaid = order?.paymentStatus === 'COMPLETED';
    const isConfirmed = Boolean(order && !isCancelled && (isCod || isPaid));
    const canRetry = Boolean(order && !isCod && order.orderStatus === 'PENDING'
        && ['PENDING', 'FAILED'].includes(order.paymentStatus)
        && (!order.paymentExpiresAt || new Date(order.paymentExpiresAt).getTime() > Date.now()));
    const state = !order ? 'missing' : isCancelled ? 'cancelled'
        : order.paymentStatus === 'FAILED' && !isCod ? 'failed'
            : order.paymentStatus === 'PROCESSING' && !isCod ? 'processing'
                : isConfirmed ? 'confirmed' : 'pending';

    return (
        <main className="mx-auto flex min-h-[65vh] max-w-2xl items-center justify-center px-4 py-12">
            <section className="w-full rounded-2xl border p-6 text-center shadow-sm sm:p-9">
                {isLoading ? (
                    <p role="status" className="text-gray-600">Verifying your order…</p>
                ) : order ? (
                    <>
                        <div className={`mx-auto flex h-16 w-16 items-center justify-center rounded-full text-3xl ${state === 'confirmed' ? 'bg-green-100 text-green-700' : state === 'failed' || state === 'cancelled' ? 'bg-red-100 text-red-700' : 'bg-amber-100 text-amber-800'}`} aria-hidden="true">
                            {state === 'confirmed' ? '✓' : state === 'failed' || state === 'cancelled' ? '!' : '…'}
                        </div>
                        <h1 className="mt-5 text-3xl font-bold">
                            {state === 'confirmed' ? (isCod ? 'Order received' : 'Payment confirmed')
                                : state === 'failed' ? 'Payment failed'
                                    : state === 'processing' ? 'Payment processing'
                                        : state === 'cancelled' ? 'Order cancelled' : 'Payment not confirmed yet'}
                        </h1>
                        <p role={state === 'failed' ? 'alert' : 'status'} className={`mt-3 ${state === 'failed' ? 'text-red-800' : 'text-gray-600'}`}>
                            {state === 'confirmed' && isCod ? 'Your cash-on-delivery order is recorded. Payment will be collected after delivery.' : null}
                            {state === 'confirmed' && !isCod ? 'Stripe verified your online payment and your order is being prepared.' : null}
                            {state === 'failed' ? 'Your payment was unsuccessful, so this order is not confirmed. Retry payment or cancel it from My Orders.' : null}
                            {state === 'processing' ? 'Stripe is still processing your payment. The order will be confirmed only after payment is verified.' : null}
                            {state === 'pending' ? 'We have not received verified payment for this order yet. Do not place another order while this payment is being checked.' : null}
                            {state === 'cancelled' && isPaid ? 'This order was cancelled after payment. Any applicable refund is being reconciled.' : null}
                            {state === 'cancelled' && !isPaid ? 'This order was cancelled and is not awaiting payment.' : null}
                        </p>
                        <div className="mt-6 rounded-lg bg-gray-50 p-4 text-left">
                            <p className="text-xs uppercase tracking-wider text-gray-500">Order reference</p>
                            <p className="mt-2 break-all font-semibold">{order.id}</p>
                            <p className="mt-3 text-lg font-semibold">{formatINR(order.totalAmount)}</p>
                            <p className="mt-1 text-sm text-gray-600">Order: {order.orderStatus}</p>
                            <p className="mt-1 text-sm text-gray-600">Payment: {order.paymentMethod || 'Online'} · {order.paymentStatus || 'PENDING'}</p>
                        </div>
                        <div className="mt-6 flex flex-col justify-center gap-3 sm:flex-row">
                            {canRetry && <Link to={`/retry-payment/${encodeURIComponent(order.id)}`} className="rounded-full bg-gray-900 px-6 py-3 font-semibold text-white">Retry payment</Link>}
                            <Link to={`/account-details/orders?order=${encodeURIComponent(order.id)}`} className="rounded-full border px-6 py-3">View order details</Link>
                            <Link to="/products" className="rounded-full border px-6 py-3">Continue shopping</Link>
                        </div>
                    </>
                ) : (
                    <>
                        <h1 className="text-2xl font-bold">Order not verified</h1>
                        <p role="alert" className="mt-3 text-gray-600">{error}</p>
                        <Link to="/account-details/orders" className="mt-6 inline-block underline">Check My Orders</Link>
                    </>
                )}
            </section>
        </main>
    );
};

export default OrderConfirmed;
