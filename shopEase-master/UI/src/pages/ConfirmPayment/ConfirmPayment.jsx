import { useEffect, useState } from 'react';
import { useDispatch } from 'react-redux';
import { Link, useNavigate } from 'react-router-dom';
import { confirmPaymentAPI } from '../../api/order';
import { clearCart } from '../../store/actions/cartAction';
import { formatApiError } from '../../utils/format';

const ConfirmPayment = () => {
    const dispatch = useDispatch();
    const navigate = useNavigate();
    const [state, setState] = useState({ status: 'VERIFYING', orderId: '', message: '' });

    useEffect(() => {
        let active = true;
        const params = new URLSearchParams(window.location.search);
        const paymentIntent = params.get('payment_intent');
        window.history.replaceState({}, document.title, window.location.pathname);

        if (!paymentIntent) {
            setState({ status: 'FAILED', orderId: '', message: 'Stripe did not return a payment reference. Check My Orders before trying again.' });
            return undefined;
        }

        confirmPaymentAPI({ paymentIntent })
            .then(result => {
                if (!active) return;
                const status = result?.status ?? 'PENDING';
                if (status === 'COMPLETED') {
                    dispatch(clearCart());
                    navigate(`/orderConfirmed?orderId=${encodeURIComponent(result.orderId)}`, { replace: true });
                    return;
                }
                setState({
                    status,
                    orderId: result?.orderId ?? '',
                    message: result?.message || (status === 'FAILED'
                        ? 'Payment failed. Your order is not confirmed. Retry or cancel it from My Orders.'
                        : status === 'PROCESSING'
                            ? 'Stripe is still processing your payment. Your order is not confirmed yet.'
                            : status === 'REFUND_PENDING'
                                ? 'Payment completed after this order was cancelled. Any refund is being reconciled.'
                                : 'Payment has not been verified yet. Your order is not confirmed.')
                });
            })
            .catch(error => {
                if (!active) return;
                setState({ status: 'FAILED', orderId: '', message: formatApiError(error, 'We could not verify this payment. Check My Orders before trying again.') });
            });

        return () => { active = false; };
    }, [dispatch, navigate]);

    const failed = state.status === 'FAILED';
    const processing = state.status === 'PROCESSING' || state.status === 'PENDING';
    return (
        <main className="mx-auto flex min-h-[60vh] max-w-xl flex-col justify-center px-4 py-12">
            <section className="rounded-2xl border border-gray-200 p-6 text-center shadow-sm sm:p-8">
                {state.status === 'VERIFYING' ? <p role="status" className="text-gray-600">Verifying your payment with Stripe…</p> : <>
                    <div className={`mx-auto flex h-14 w-14 items-center justify-center rounded-full text-2xl ${failed ? 'bg-red-100 text-red-700' : processing ? 'bg-amber-100 text-amber-800' : 'bg-gray-100 text-gray-700'}`} aria-hidden="true">{failed ? '!' : '…'}</div>
                    <h1 className="mt-4 text-2xl font-bold">{failed ? 'Payment failed' : state.status === 'REFUND_PENDING' ? 'Payment refund in progress' : 'Payment processing'}</h1>
                    <p role={failed ? 'alert' : 'status'} className={`mt-3 text-sm ${failed ? 'text-red-800' : 'text-gray-600'}`}>{state.message}</p>
                    <div className="mt-6 flex flex-col justify-center gap-3 sm:flex-row">
                        <Link to={state.orderId ? `/account-details/orders?order=${encodeURIComponent(state.orderId)}` : '/account-details/orders'} className="rounded-full bg-gray-900 px-6 py-3 font-semibold text-white">Check My Orders</Link>
                        <Link to="/products" className="rounded-full border px-6 py-3">Continue shopping</Link>
                    </div>
                </>}
            </section>
        </main>
    );
};

export default ConfirmPayment;
