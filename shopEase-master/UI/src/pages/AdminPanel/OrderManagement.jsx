import { useCallback, useEffect, useState } from 'react';
import moment from 'moment';
import {
    cancelAdminOrderAPI,
    collectCodPaymentAPI,
    confirmCodOrderAPI,
    fetchAdminOrderAPI,
    fetchAdminOrderStatisticsAPI,
    fetchAdminOrdersAPI,
    refundAdminOrderAPI,
    retryAdminRefundAPI,
    updateAdminOrderStatusAPI,
    updateExpectedDeliveryAPI,
    updateOrderShipmentAPI
} from '../../api/order';
import { formatApiError, formatINR } from '../../utils/format';

const initialFilters = { q: '', orderStatus: '', paymentMethod: '', paymentStatus: '', refundStatus: '', from: '', to: '', sortBy: 'orderDate', sortDirection: 'desc' };
const statuses = ['PENDING', 'IN_PROGRESS', 'SHIPPED', 'DELIVERED', 'CANCELLED'];
const pretty = value => value ? String(value).replaceAll('_', ' ').toLowerCase().replace(/\b\w/g, letter => letter.toUpperCase()) : '—';
const timestamp = value => value ? moment(value).format('D MMM YYYY, h:mm A') : '—';
const inputClass = 'h-10 w-full rounded-lg border border-gray-300 bg-white px-3 text-sm focus:border-gray-900 focus:outline-none focus:ring-1 focus:ring-gray-900';
const buttonClass = 'inline-flex min-h-10 items-center justify-center rounded-lg border border-gray-300 bg-white px-3 py-2 text-sm font-medium text-gray-800 hover:bg-gray-50 disabled:cursor-not-allowed disabled:opacity-50';
const primaryButton = 'inline-flex min-h-10 items-center justify-center rounded-lg bg-gray-900 px-3 py-2 text-sm font-semibold text-white hover:bg-gray-700 disabled:cursor-not-allowed disabled:opacity-50';
const STAT_ITEMS = [
    ['totalOrders', 'All orders'], ['pendingOrders', 'Pending'], ['confirmedOrders', 'COD confirmed'], ['inProgressOrders', 'Processing'],
    ['shippedOrders', 'Shipped'], ['deliveredOrders', 'Delivered'], ['cancelledOrders', 'Cancelled']
];

const OrderManagement = () => {
    const [filters, setFilters] = useState(initialFilters);
    const [appliedFilters, setAppliedFilters] = useState(initialFilters);
    const [page, setPage] = useState(1);
    const [pageData, setPageData] = useState({ content: [], totalElements: 0, totalPages: 0 });
    const [statistics, setStatistics] = useState(null);
    const [selectedId, setSelectedId] = useState('');
    const [selectedOrder, setSelectedOrder] = useState(null);
    const [loading, setLoading] = useState(true);
    const [actionKey, setActionKey] = useState('');
    const [refreshVersion, setRefreshVersion] = useState(0);
    const [error, setError] = useState('');
    const [notice, setNotice] = useState('');
    const [shipment, setShipment] = useState({ carrier: '', trackingNumber: '', trackingUrl: '', expectedDeliveryDate: '', deliveryNotes: '' });
    const [expectedDate, setExpectedDate] = useState('');

    const refresh = useCallback(() => setRefreshVersion(version => version + 1), []);

    useEffect(() => {
        let active = true;
        setLoading(true);
        const params = { page, size: 15 };
        Object.entries(appliedFilters).forEach(([key, value]) => { if (value) params[key] = value; });
        fetchAdminOrdersAPI(params)
            .then(result => { if (active) setPageData(result); })
            .catch(requestError => { if (active) setError(formatApiError(requestError, 'Orders could not be loaded.')); })
            .finally(() => { if (active) setLoading(false); });
        return () => { active = false; };
    }, [appliedFilters, page, refreshVersion]);

    useEffect(() => {
        let active = true;
        fetchAdminOrderStatisticsAPI().then(result => { if (active) setStatistics(result); })
            .catch(requestError => { if (active) setError(formatApiError(requestError, 'Order statistics could not be loaded.')); });
        return () => { active = false; };
    }, [refreshVersion]);

    useEffect(() => {
        if (!selectedId) { setSelectedOrder(null); return undefined; }
        let active = true;
        fetchAdminOrderAPI(selectedId)
            .then(order => {
                if (!active) return;
                setSelectedOrder(order);
                setShipment({
                    carrier: order.shipmentCarrier ?? '', trackingNumber: order.shipmentNumber ?? '',
                    trackingUrl: order.shipmentTrackingUrl ?? '', expectedDeliveryDate: order.expectedDeliveryDate ? moment(order.expectedDeliveryDate).format('YYYY-MM-DDTHH:mm') : '',
                    deliveryNotes: order.deliveryNotes ?? ''
                });
                setExpectedDate(order.expectedDeliveryDate ? moment(order.expectedDeliveryDate).format('YYYY-MM-DDTHH:mm') : '');
            })
            .catch(requestError => { if (active) setError(formatApiError(requestError, 'Order details could not be loaded.')); });
        return () => { active = false; };
    }, [selectedId, refreshVersion]);

    const runAction = async (key, action, successMessage) => {
        if (!selectedId) return;
        setError('');
        setNotice('');
        setActionKey(key);
        try {
            await action();
            setNotice(successMessage);
            refresh();
        } catch (requestError) {
            setError(formatApiError(requestError, 'That order update could not be completed.'));
        } finally {
            setActionKey('');
        }
    };

    const submitFilters = event => {
        event.preventDefault();
        setPage(1);
        setAppliedFilters({ ...filters });
        setSelectedId('');
        setError('');
        setNotice('');
    };

    const updateFilter = event => setFilters(current => ({ ...current, [event.target.name]: event.target.value }));
    const selected = selectedOrder;
    const cancelAllowed = selected && ['PENDING', 'IN_PROGRESS'].includes(selected.orderStatus) && !selected.shipmentDate;
    const onlinePaid = selected?.paymentMethod !== 'COD' && selected?.paymentStatus === 'COMPLETED';
    const canProcessPaidOrder = selected?.orderStatus === 'PENDING' && onlinePaid;
    const canRefund = selected?.orderStatus === 'CANCELLED' && onlinePaid && !selected?.refundStatus;
    const confirmAction = (message, key, action, successMessage) => {
        if (window.confirm(message)) runAction(key, action, successMessage);
    };

    return <section className="space-y-5 p-3 sm:p-5" aria-labelledby="admin-orders-title">
        <header className="flex flex-col gap-2 sm:flex-row sm:items-end sm:justify-between">
            <div><p className="text-xs font-semibold uppercase tracking-[0.18em] text-gray-500">Operations</p><h1 id="admin-orders-title" className="mt-1 text-2xl font-semibold text-gray-950">Order management</h1><p className="mt-1 text-sm text-gray-600">Review fulfillment, delivery, payment and refund status.</p></div>
            <button type="button" className={buttonClass} onClick={refresh}>Refresh orders</button>
        </header>

        <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 xl:grid-cols-7">
            {STAT_ITEMS.map(([key, label]) => <div key={key} className="rounded-xl border border-gray-200 bg-white p-4 shadow-sm">
                <p className="text-xs font-medium text-gray-500">{label}</p><p className="mt-2 text-2xl font-semibold tabular-nums text-gray-950">{statistics?.[key] ?? '—'}</p>
            </div>)}
        </div>
        <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
            {[["pendingRefunds", "Pending refunds"], ["completedRefunds", "Completed refunds"], ["failedRefunds", "Failed refunds"]].map(([key, label]) => <div key={key} className="rounded-xl border border-gray-200 bg-white p-4 shadow-sm">
                <p className="text-xs font-medium text-gray-500">{label}</p><p className="mt-2 text-2xl font-semibold tabular-nums text-gray-950">{statistics?.[key] ?? '—'}</p>
            </div>)}
        </div>
        {statistics && <div className="grid gap-3 sm:grid-cols-2">
            <div className="rounded-xl border border-gray-200 bg-white p-4"><p className="text-sm text-gray-500">Collected payments</p><p className="mt-1 text-xl font-semibold">{formatINR(statistics.collectedRevenue)}</p></div>
            <div className="rounded-xl border border-gray-200 bg-white p-4"><p className="text-sm text-gray-500">Refunds completed</p><p className="mt-1 text-xl font-semibold">{formatINR(statistics.refundedTotal)}</p><p className="mt-1 text-xs text-gray-500">{statistics.pendingRefunds ?? 0} pending · {statistics.failedRefunds ?? 0} need review</p></div>
        </div>}

        {error && <p role="alert" className="rounded-lg bg-red-50 p-3 text-sm text-red-800">{error}</p>}
        {notice && <p role="status" className="rounded-lg bg-emerald-50 p-3 text-sm text-emerald-800">{notice}</p>}

        <form onSubmit={submitFilters} className="grid gap-3 rounded-xl border border-gray-200 bg-white p-4 sm:grid-cols-2 lg:grid-cols-4">
            <label className="text-xs font-medium text-gray-600">Search order or customer
                <input className={`${inputClass} mt-1`} name="q" value={filters.q} onChange={updateFilter} placeholder="Order ID, name or email" />
            </label>
            <label className="text-xs font-medium text-gray-600">Order status
                <select className={`${inputClass} mt-1`} name="orderStatus" value={filters.orderStatus} onChange={updateFilter}><option value="">All statuses</option>{statuses.map(status => <option key={status} value={status}>{pretty(status)}</option>)}</select>
            </label>
            <label className="text-xs font-medium text-gray-600">Payment method
                <select className={`${inputClass} mt-1`} name="paymentMethod" value={filters.paymentMethod} onChange={updateFilter}><option value="">All methods</option><option value="ONLINE">Online · awaiting method</option><option value="CARD">Card</option><option value="UPI">UPI</option><option value="COD">Cash on delivery</option></select>
            </label>
            <label className="text-xs font-medium text-gray-600">Payment status
                <select className={`${inputClass} mt-1`} name="paymentStatus" value={filters.paymentStatus} onChange={updateFilter}><option value="">All payments</option><option value="PENDING">Pending</option><option value="PROCESSING">Processing</option><option value="COMPLETED">Completed</option><option value="FAILED">Failed</option></select>
            </label>
            <label className="text-xs font-medium text-gray-600">Refund status
                <select className={`${inputClass} mt-1`} name="refundStatus" value={filters.refundStatus} onChange={updateFilter}><option value="">All refunds</option><option value="PENDING">Pending</option><option value="PROCESSING">Processing</option><option value="SUCCEEDED">Succeeded</option><option value="FAILED">Failed</option></select>
            </label>
            <label className="text-xs font-medium text-gray-600">From date<input className={`${inputClass} mt-1`} name="from" type="date" value={filters.from} onChange={updateFilter} /></label>
            <label className="text-xs font-medium text-gray-600">To date<input className={`${inputClass} mt-1`} name="to" type="date" value={filters.to} onChange={updateFilter} /></label>
            <label className="text-xs font-medium text-gray-600">Sort by<select className={`${inputClass} mt-1`} name="sortBy" value={filters.sortBy} onChange={updateFilter}><option value="orderDate">Order date</option><option value="totalAmount">Order amount</option></select></label>
            <label className="text-xs font-medium text-gray-600">Direction<select className={`${inputClass} mt-1`} name="sortDirection" value={filters.sortDirection} onChange={updateFilter}><option value="desc">Newest / highest first</option><option value="asc">Oldest / lowest first</option></select></label>
            <div className="flex items-end gap-2"><button type="submit" className={primaryButton}>Apply filters</button><button type="button" className={buttonClass} onClick={() => { setFilters(initialFilters); setAppliedFilters(initialFilters); setPage(1); }}>Clear</button></div>
        </form>

        <div className="overflow-hidden rounded-xl border border-gray-200 bg-white shadow-sm">
            <div className="flex items-center justify-between border-b border-gray-200 px-4 py-3"><h2 className="font-semibold">Orders</h2><span className="text-sm text-gray-500">{pageData.totalElements ?? 0} total</span></div>
            {loading ? <p role="status" className="p-6 text-sm text-gray-600">Loading orders…</p> : pageData.content?.length ? <div className="divide-y divide-gray-100">
                {pageData.content.map(order => <article key={order.id} className={`grid gap-3 p-4 lg:grid-cols-[minmax(0,1.5fr)_minmax(0,1fr)_minmax(0,1fr)_auto] lg:items-center ${selectedId === order.id ? 'bg-gray-50' : ''}`}>
                    <div className="min-w-0"><p className="break-all text-sm font-semibold text-gray-900">{order.id}</p><p className="mt-1 truncate text-sm text-gray-600">{order.customerName || 'Customer'} · {order.customerEmail || '—'}</p><p className="mt-1 text-xs text-gray-500">{timestamp(order.orderDate)}</p></div>
                    <div><span className="inline-flex rounded-full bg-gray-100 px-2.5 py-1 text-xs font-medium">{pretty(order.orderStatus)}</span><p className={`mt-1 text-xs ${order.paymentStatus === 'FAILED' && order.paymentMethod !== 'COD' ? 'font-semibold text-red-700' : 'text-gray-500'}`}>{order.paymentStatus === 'FAILED' && order.paymentMethod !== 'COD' ? 'Payment failed · not confirmed' : `${pretty(order.paymentMethod)} · ${pretty(order.paymentStatus)}`}</p></div>
                    <div><p className="font-semibold text-gray-900">{formatINR(order.totalAmount)}</p><p className="mt-1 text-xs text-gray-500">Refund: {pretty(order.refundStatus)}</p></div>
                    <button type="button" className={selectedId === order.id ? primaryButton : buttonClass} onClick={() => { setSelectedId(selectedId === order.id ? '' : order.id); setError(''); }}>{selectedId === order.id ? 'Selected' : 'Manage'}</button>
                </article>)}
            </div> : <div className="p-8 text-center"><h3 className="font-medium">No matching orders</h3><p className="mt-1 text-sm text-gray-500">Try changing the filters or search terms.</p></div>}
            <div className="flex flex-col gap-3 border-t border-gray-200 p-3 sm:flex-row sm:items-center sm:justify-between">
                <p className="text-sm text-gray-500">Page {pageData.page || page} of {Math.max(1, pageData.totalPages || 0)}</p>
                <div className="flex gap-2"><button type="button" className={buttonClass} disabled={page <= 1 || loading} onClick={() => setPage(current => Math.max(1, current - 1))}>Previous</button><button type="button" className={buttonClass} disabled={loading || page >= (pageData.totalPages || 0)} onClick={() => setPage(current => current + 1)}>Next</button></div>
            </div>
        </div>

        {selected && <section className="space-y-4 rounded-xl border border-gray-200 bg-white p-4 shadow-sm sm:p-5" aria-labelledby="selected-order-title">
            <div className="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between"><div><p className="text-xs font-semibold uppercase tracking-wider text-gray-500">Selected order</p><h2 id="selected-order-title" className="mt-1 break-all text-lg font-semibold">{selected.id}</h2></div><span className="w-fit rounded-full bg-gray-100 px-3 py-1 text-sm font-medium">{pretty(selected.orderStatus)}</span></div>
            <div className="grid gap-3 text-sm sm:grid-cols-2 lg:grid-cols-4">
                <div><p className="text-gray-500">Customer</p><p className="font-medium">{selected.customerName || 'Customer'}</p><a className="break-all underline" href={`mailto:${selected.customerEmail}`}>{selected.customerEmail}</a><p>{selected.customerPhoneNumber || selected.address?.phoneNumber || 'No phone number'}</p></div>
                <div><p className="text-gray-500">Payment</p><p className="font-medium">{pretty(selected.paymentMethod)} · {pretty(selected.paymentStatus)}</p><p>{formatINR(selected.totalAmount)}</p></div>
                <div><p className="text-gray-500">Refund</p><p className="font-medium">{pretty(selected.refundStatus)}</p>{selected.refund && <><p>{formatINR(selected.refund.amount)} · {pretty(selected.refund.status)}</p>{selected.refund.lastError && <p className="mt-1 text-red-700">{selected.refund.lastError}</p>}</>}</div>
                <div><p className="text-gray-500">Delivery</p><p className="font-medium">{selected.shipmentCarrier || 'Not shipped'}</p>{selected.shipmentNumber && <p className="break-all">{selected.shipmentNumber}</p>}<p className="mt-1">Estimated: {timestamp(selected.expectedDeliveryDate)}</p><p>Delivered: {timestamp(selected.actualDeliveryDate)}</p></div>
            </div>
            <div className="flex flex-wrap gap-2 border-y border-gray-100 py-4">
                {selected.orderStatus === 'PENDING' && selected.paymentMethod === 'COD' && <button className={primaryButton} disabled={Boolean(actionKey)} onClick={() => confirmAction('Confirm this cash-on-delivery order for fulfillment?', 'cod', () => confirmCodOrderAPI(selected.id), 'COD order confirmed.')}>{actionKey === 'cod' ? 'Confirming…' : 'Confirm COD order'}</button>}
                {canProcessPaidOrder && <button className={primaryButton} disabled={Boolean(actionKey)} onClick={() => confirmAction('Move this paid order into processing?', 'processing', () => updateAdminOrderStatusAPI(selected.id, 'IN_PROGRESS', 'Payment verified'), 'Order moved to processing.')}>{actionKey === 'processing' ? 'Updating…' : 'Move to processing'}</button>}
                {selected.orderStatus === 'SHIPPED' && <button className={primaryButton} disabled={Boolean(actionKey)} onClick={() => confirmAction('Mark this shipment as delivered?', 'delivered', () => updateAdminOrderStatusAPI(selected.id, 'DELIVERED', 'Delivery confirmed'), 'Order marked delivered.')}>{actionKey === 'delivered' ? 'Updating…' : 'Mark delivered'}</button>}
                {selected.orderStatus === 'DELIVERED' && selected.paymentMethod === 'COD' && selected.paymentStatus !== 'COMPLETED' && <button className={primaryButton} disabled={Boolean(actionKey)} onClick={() => confirmAction('Confirm that cash was collected for this delivered order?', 'collect', () => collectCodPaymentAPI(selected.id), 'COD payment collection recorded.')}>{actionKey === 'collect' ? 'Saving…' : 'Record COD payment'}</button>}
                {cancelAllowed && <button className={buttonClass} disabled={Boolean(actionKey)} onClick={() => { const reason = window.prompt('Cancellation reason for the audit record:'); if (reason !== null) confirmAction('Cancel this unshipped order? Any eligible refund will be queued.', 'cancel', () => cancelAdminOrderAPI(selected.id, reason), 'Order cancelled. Any eligible refund has been queued.'); }}>Cancel order</button>}
                {canRefund && <button className={buttonClass} disabled={Boolean(actionKey)} onClick={() => confirmAction('Queue a full Stripe refund for this cancelled online order?', 'refund', () => refundAdminOrderAPI(selected.id), 'Refund request queued for processing.')}>Queue refund</button>}
                {selected.refundStatus === 'FAILED' && <button className={buttonClass} disabled={Boolean(actionKey)} onClick={() => confirmAction('Retry this failed refund using its original Stripe idempotency key?', 'refundRetry', () => retryAdminRefundAPI(selected.id), 'Refund retry submitted for reconciliation.')}>{actionKey === 'refundRetry' ? 'Retrying…' : 'Retry failed refund'}</button>}
            </div>

            {(selected.orderStatus === 'IN_PROGRESS' || selected.orderStatus === 'SHIPPED') && <form className="grid gap-3 rounded-lg bg-gray-50 p-4 sm:grid-cols-2 lg:grid-cols-3" onSubmit={event => { event.preventDefault(); runAction('shipment', () => updateOrderShipmentAPI(selected.id, { ...shipment, shipmentDate: selected.shipmentDate || null, expectedDeliveryDate: shipment.expectedDeliveryDate ? new Date(shipment.expectedDeliveryDate).toISOString() : null }), 'Shipment details saved.'); }}>
                <div className="sm:col-span-2 lg:col-span-3"><h3 className="font-semibold">Shipment and tracking</h3><p className="mt-1 text-xs text-gray-500">Saving complete shipment details moves a processing order to Shipped.</p></div>
                <label className="text-xs font-medium text-gray-600">Carrier<input required maxLength="120" className={`${inputClass} mt-1`} value={shipment.carrier} onChange={event => setShipment({ ...shipment, carrier: event.target.value })} /></label>
                <label className="text-xs font-medium text-gray-600">Tracking number<input required maxLength="160" className={`${inputClass} mt-1`} value={shipment.trackingNumber} onChange={event => setShipment({ ...shipment, trackingNumber: event.target.value })} /></label>
                <label className="text-xs font-medium text-gray-600">Tracking URL<input type="url" className={`${inputClass} mt-1`} value={shipment.trackingUrl} onChange={event => setShipment({ ...shipment, trackingUrl: event.target.value })} placeholder="https://…" /></label>
                <label className="text-xs font-medium text-gray-600">Expected delivery<input type="datetime-local" className={`${inputClass} mt-1`} value={shipment.expectedDeliveryDate} onChange={event => setShipment({ ...shipment, expectedDeliveryDate: event.target.value })} /></label>
                <label className="text-xs font-medium text-gray-600 sm:col-span-2">Delivery notes<textarea rows="2" maxLength="1000" className="mt-1 w-full rounded-lg border border-gray-300 p-3 text-sm focus:border-gray-900 focus:outline-none" value={shipment.deliveryNotes} onChange={event => setShipment({ ...shipment, deliveryNotes: event.target.value })} /></label>
                <div className="flex items-end"><button type="submit" className={primaryButton} disabled={Boolean(actionKey)}>{actionKey === 'shipment' ? 'Saving…' : 'Save shipment details'}</button></div>
            </form>}

            {selected.orderStatus !== 'PENDING' && !['CANCELLED', 'DELIVERED'].includes(selected.orderStatus) && <form className="flex flex-col gap-2 sm:flex-row sm:items-end" onSubmit={event => { event.preventDefault(); if (expectedDate) runAction('expected', () => updateExpectedDeliveryAPI(selected.id, new Date(expectedDate).toISOString()), 'Expected delivery date updated.'); }}>
                <label className="text-xs font-medium text-gray-600">Update expected delivery<input type="datetime-local" className={`${inputClass} mt-1 sm:w-64`} value={expectedDate} onChange={event => setExpectedDate(event.target.value)} /></label><button className={buttonClass} disabled={!expectedDate || Boolean(actionKey)} type="submit">Save delivery date</button>
            </form>}

            <div className="grid gap-4 lg:grid-cols-2">
                <div><h3 className="mb-2 font-semibold">Items</h3><div className="space-y-2">{(selected.orderItemList ?? []).map(item => {
                    const product = item.product ?? {};
                    const variant = product.variants?.find(value => value.id === item.productVariantId);
                    const image = product.thumbnail || product.productResources?.find(value => value.isPrimary)?.url || product.productResources?.[0]?.url;
                    return <div key={item.id} className="flex min-w-0 gap-3 rounded-lg bg-gray-50 p-3 text-sm">
                        {image ? <img src={image} alt={product.name || 'Product'} className="h-16 w-12 shrink-0 rounded object-cover" /> : null}
                        <div className="min-w-0 flex-1"><p className="font-medium">{product.name || item.name || 'Product'}</p><p className="text-gray-500">{variant ? `${variant.color} · ${variant.size} · ` : ''}Qty {item.quantity}</p><p className="text-gray-500">{formatINR(item.itemPrice)} each</p></div>
                        <span className="shrink-0 self-center font-medium">{formatINR(Number(item.itemPrice) * Number(item.quantity))}</span>
                    </div>;
                })}</div>
                    {selected.address && <address className="mt-3 rounded-lg border border-gray-200 p-3 text-sm not-italic leading-5"><p className="font-semibold">Delivery address</p><p>{selected.address.name}</p><p>{selected.address.street}</p><p>{selected.address.city}, {selected.address.state} {selected.address.zipCode}</p><p>{selected.address.phoneNumber}</p></address>}
                </div>
                <div><h3 className="mb-2 font-semibold">Status history</h3>{selected.statusHistory?.length ? <ol className="space-y-3 border-l border-gray-200 pl-4">{selected.statusHistory.map((entry, index) => <li key={`${entry.changedAt}-${index}`} className="text-sm"><p className="font-medium">{pretty(entry.newStatus)}</p><p className="text-gray-500">{timestamp(entry.changedAt)} · {entry.actor || 'System'}{entry.note ? ` · ${entry.note}` : ''}</p></li>)}</ol> : <p className="text-sm text-gray-500">No status updates recorded yet.</p>}</div>
            </div>
            {selected.cancellationReason && <div className="rounded-lg bg-amber-50 p-3 text-sm"><p className="font-semibold">Cancellation record · {timestamp(selected.cancelledAt)}</p><p className="mt-1">{selected.cancellationReason}</p></div>}
        </section>}
    </section>;
};

export default OrderManagement;
