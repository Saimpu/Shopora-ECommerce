import { useEffect, useMemo, useState } from 'react';
import { useDispatch, useSelector } from 'react-redux';
import { Link, useSearchParams } from 'react-router-dom';
import moment from 'moment';
import { cancelOrderAPI, fetchOrdersAPI } from '../../api/order';
import { loadOrders, selectAllOrders } from '../../store/features/user';
import Timeline from '../../components/Timeline/Timeline';
import { getStepCount } from '../../utils/order-util';
import { formatINR, formatApiError } from '../../utils/format';

const filterMatches = (order, filter) => {
    if (filter === 'ACTIVE') return ['PENDING', 'IN_PROGRESS', 'SHIPPED'].includes(order.orderStatus);
    if (filter === 'DELIVERED') return order.orderStatus === 'DELIVERED';
    return order.orderStatus === 'CANCELLED';
};

const canCustomerCancel = order => ['PENDING', 'IN_PROGRESS'].includes(order.orderStatus) && !order.shipmentDate;
const displayDate = value => value ? moment(value).format('D MMM YYYY, h:mm A') : '—';
const isOnlinePayment = order => order?.paymentMethod && order.paymentMethod !== 'COD';
const canRetryPayment = order => isOnlinePayment(order)
    && order.orderStatus === 'PENDING'
    && ['PENDING', 'FAILED'].includes(order.paymentStatus)
    && (!order.paymentExpiresAt || new Date(order.paymentExpiresAt).getTime() > Date.now());
const paymentLabel = order => {
    if (isOnlinePayment(order) && order.paymentStatus === 'FAILED') return 'Payment Failed';
    if (isOnlinePayment(order) && order.paymentStatus === 'PROCESSING') return 'Payment Processing';
    if (isOnlinePayment(order) && order.paymentStatus === 'PENDING') return 'Awaiting Payment';
    return order.orderStatus?.replaceAll('_', ' ') ?? '—';
};

const Orders = () => {
    const dispatch = useDispatch();
    const [searchParams] = useSearchParams();
    const orders = useSelector(selectAllOrders);
    const [filter, setFilter] = useState('ACTIVE');
    const [selectedOrderId, setSelectedOrderId] = useState('');
    const [error, setError] = useState('');
    const [isLoading, setIsLoading] = useState(true);
    const [cancellingId, setCancellingId] = useState('');

    const refreshOrders = async () => {
        const result = await fetchOrdersAPI();
        dispatch(loadOrders(Array.isArray(result) ? result : []));
    };

    useEffect(() => {
        let active = true;
        fetchOrdersAPI()
            .then(result => { if (active) dispatch(loadOrders(Array.isArray(result) ? result : [])); })
            .catch(requestError => { if (active) setError(formatApiError(requestError, 'Your orders could not be loaded.')); })
            .finally(() => { if (active) setIsLoading(false); });
        return () => { active = false; };
    }, [dispatch]);

    const visibleOrders = useMemo(() => orders.filter(order => filterMatches(order, filter)), [filter, orders]);

    useEffect(() => {
        const orderId = searchParams.get('order');
        if (orderId && orders.some(order => order.id === orderId)) setSelectedOrderId(orderId);
    }, [orders, searchParams]);

    const cancelOrder = async order => {
        if (!canCustomerCancel(order)) return;
        const reason = window.prompt('Would you like to tell us why you are cancelling?');
        if (reason === null) return;
        if (!window.confirm('Cancel this order? If an online payment was completed, ShopEase will queue a refund.')) return;
        setError('');
        setCancellingId(order.id);
        try {
            await cancelOrderAPI(order.id, reason.trim());
            await refreshOrders();
        } catch (requestError) {
            setError(formatApiError(requestError, 'This order cannot be cancelled in its current state.'));
        } finally {
            setCancellingId('');
        }
    };

    if (isLoading) return <p role="status" className="p-6 text-gray-600">Loading your orders…</p>;

    return (
        <section aria-labelledby="my-orders-heading">
            <div className="flex flex-col gap-3 sm:flex-row sm:items-end sm:justify-between">
                <div><h1 id="my-orders-heading" className="text-2xl font-semibold">My orders</h1><p className="mt-1 text-sm text-gray-600">Follow deliveries, payment updates and refunds in one place.</p></div>
                <label className="text-sm">Show
                    <select value={filter} onChange={event => setFilter(event.target.value)} className="ml-2 h-10 rounded-lg border border-gray-300 bg-white px-3 focus:border-gray-900 focus:outline-none">
                        <option value="ACTIVE">Active</option>
                        <option value="DELIVERED">Delivered</option>
                        <option value="CANCELLED">Cancelled</option>
                    </select>
                </label>
            </div>
            {error && <p role="alert" className="mt-4 rounded-lg bg-red-50 p-3 text-sm text-red-700">{error}</p>}
            {visibleOrders.length ? (
                <div className="mt-5 space-y-4">
                    {visibleOrders.map(order => {
                        const expanded = selectedOrderId === order.id;
                        const address = order.address;
                        return (
                            <article key={order.id} className="overflow-hidden rounded-xl border border-gray-200 bg-white shadow-sm">
                                <div className="bg-gray-50 p-4 sm:p-5">
                                    <div className="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
                                        <div className="min-w-0"><p className="text-xs uppercase tracking-wider text-gray-500">Order reference</p><p className="mt-1 break-all font-semibold">{order.id}</p></div>
                                        <span className={`w-fit rounded-full px-3 py-1 text-sm font-medium ring-1 ${order.paymentStatus === 'FAILED' && isOnlinePayment(order) ? 'bg-red-50 text-red-800 ring-red-200' : order.paymentStatus === 'PROCESSING' && isOnlinePayment(order) ? 'bg-amber-50 text-amber-900 ring-amber-200' : 'bg-white text-gray-800 ring-gray-200'}`}>{paymentLabel(order)}</span>
                                    </div>
                                    <div className="mt-4 grid gap-2 text-sm text-gray-600 sm:grid-cols-2 lg:grid-cols-4">
                                        <p>Placed {order.orderDate ? moment(order.orderDate).format('D MMM YYYY') : 'date unavailable'}</p>
                                        <p>Total <strong className="text-gray-900">{formatINR(order.totalAmount)}</strong></p>
                                        <p>Payment {order.paymentMethod ?? '—'} · {order.paymentStatus ?? '—'}</p>
                                        {order.expectedDeliveryDate && <p>Expected {moment(order.expectedDeliveryDate).format('D MMM YYYY')}</p>}
                                        {order.actualDeliveryDate && <p>Delivered {moment(order.actualDeliveryDate).format('D MMM YYYY')}</p>}
                                    </div>
                                    {order.shipmentNumber && <div className="mt-3 flex flex-wrap items-center gap-x-3 gap-y-1 text-sm text-gray-600">
                                        <span>{order.shipmentCarrier ? `${order.shipmentCarrier} · ` : ''}Tracking: {order.shipmentNumber}</span>
                                        {order.shipmentTrackingUrl && <a href={order.shipmentTrackingUrl} target="_blank" rel="noopener noreferrer" className="font-medium text-gray-900 underline">Track package</a>}
                                    </div>}
                                    <div className="mt-4 flex flex-wrap gap-4">
                                        <button type="button" aria-expanded={expanded} onClick={() => setSelectedOrderId(expanded ? '' : order.id)} className="min-h-10 text-sm font-medium text-gray-900 underline underline-offset-4">{expanded ? 'Hide details' : 'View details'}</button>
                                        {canRetryPayment(order) && <Link to={`/retry-payment/${encodeURIComponent(order.id)}`} className="inline-flex min-h-10 items-center rounded-lg bg-gray-900 px-4 text-sm font-semibold text-white hover:bg-gray-700">Retry payment</Link>}
                                        {canCustomerCancel(order) && <button type="button" disabled={cancellingId === order.id} onClick={() => cancelOrder(order)} className="min-h-10 text-sm font-medium text-red-700 underline underline-offset-4 disabled:opacity-50">{cancellingId === order.id ? 'Cancelling…' : 'Cancel order'}</button>}
                                    </div>
                                    {isOnlinePayment(order) && order.paymentStatus === 'FAILED' && <p role="alert" className="mt-3 rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-800">Payment failed. This order is not confirmed. Retry payment or cancel the order.</p>}
                                    {isOnlinePayment(order) && order.paymentStatus === 'PROCESSING' && <p role="status" className="mt-3 rounded-lg border border-amber-200 bg-amber-50 p-3 text-sm text-amber-900">Your payment is still processing. The order will be confirmed after Stripe verifies it.</p>}
                                </div>
                                {expanded && <div className="space-y-5 p-4 sm:p-5">
                                    <div className="space-y-3">
                                        {(order.orderItemList ?? []).map(item => {
                                            const product = item.product ?? {};
                                            const image = product.thumbnail || product.productResources?.find(resource => resource.isPrimary)?.url || product.productResources?.[0]?.url;
                                            return <div key={item.id} className="flex min-w-0 gap-3">
                                                {image ? <img src={image} alt={product.name ?? 'Product'} className="h-20 w-16 shrink-0 rounded-lg object-cover" /> : <div className="flex h-20 w-16 shrink-0 items-center justify-center rounded-lg bg-gray-100 text-xs">No image</div>}
                                                <div className="min-w-0 flex-1">
                                                    <Link to={product.slug ? `/product/${encodeURIComponent(product.slug)}` : '/products'} className="font-medium hover:underline">{product.name ?? 'Product'}</Link>
                                                    <p className="mt-1 text-sm text-gray-600">Quantity: {item.quantity}</p>
                                                    <p className="mt-1 text-sm text-gray-600">{formatINR(item.itemPrice)} each</p>
                                                </div>
                                                <p className="shrink-0 text-right text-sm font-medium">{formatINR(Number(item.itemPrice) * Number(item.quantity))}</p>
                                            </div>;
                                        })}
                                    </div>
                                    {address && <div className="rounded-lg bg-gray-50 p-4 text-sm leading-6">
                                        <h3 className="font-semibold">Delivery address</h3>
                                        <p>{address.name}</p><p>{address.street}</p><p>{address.city}, {address.state} {address.zipCode}</p>
                                    </div>}
                                    {order.orderStatus !== 'CANCELLED' && <div><h3 className="mb-2 text-sm font-semibold">Order progress</h3><Timeline stepCount={getStepCount[order.orderStatus] ?? 0} /></div>}
                                    {order.refund && <div className="rounded-lg border border-amber-200 bg-amber-50 p-4 text-sm">
                                        <h3 className="font-semibold text-amber-950">Refund {order.refund.status?.toLowerCase()}</h3>
                                        <p className="mt-1 text-amber-900">{formatINR(order.refund.amount)} · {order.refund.reason ?? 'We will update you when processing is complete.'}</p>
                                    </div>}
                                    {order.cancellationReason && <div className="rounded-lg bg-gray-50 p-4 text-sm"><h3 className="font-semibold">Cancellation</h3><p className="mt-1 text-gray-600">{order.cancellationReason}</p><p className="mt-1 text-gray-500">{displayDate(order.cancelledAt)}</p></div>}
                                    {order.statusHistory?.length > 0 && <div>
                                        <h3 className="mb-2 text-sm font-semibold">Order updates</h3>
                                        <ol className="space-y-3 border-l border-gray-200 pl-4">
                                            {order.statusHistory.map((entry, index) => <li key={`${entry.changedAt}-${index}`} className="relative text-sm">
                                                <span className="absolute -left-[21px] top-1.5 h-2.5 w-2.5 rounded-full bg-gray-900" />
                                                <p className="font-medium">{entry.newStatus?.replaceAll('_', ' ') ?? 'Update'}</p>
                                                <p className="mt-0.5 text-gray-500">{displayDate(entry.changedAt)}{entry.note ? ` · ${entry.note}` : ''}</p>
                                            </li>)}
                                        </ol>
                                    </div>}
                                </div>}
                            </article>
                        );
                    })}
                </div>
            ) : (
                <div className="mt-5 rounded-xl border border-dashed border-gray-300 p-8 text-center">
                    <h2 className="font-semibold">{filter === 'ACTIVE' ? 'No active orders' : `No ${filter.toLowerCase()} orders`}</h2>
                    <p className="mt-2 text-sm text-gray-600">Orders placed with your account will appear here.</p>
                    <Link to="/products" className="mt-4 inline-block font-medium underline underline-offset-4">Shop products</Link>
                </div>
            )}
        </section>
    );
};

export default Orders;
