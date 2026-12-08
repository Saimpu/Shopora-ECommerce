import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { retryPaymentAPI } from '../../api/order';
import { formatApiError } from '../../utils/format';
import PaymentPage from '../PaymentPage/PaymentPage';

const RetryPayment = () => {
    const { orderId } = useParams();
    const [clientSecret, setClientSecret] = useState('');
    const [mode, setMode] = useState('loading');
    const [message, setMessage] = useState('');

    useEffect(() => {
        let active = true;
        retryPaymentAPI(orderId)
            .then(result => {
                if (!active) return;
                if (result?.paymentStatus === 'COMPLETED') {
                    window.location.replace(`/orderConfirmed?orderId=${encodeURIComponent(result.orderId)}`);
                    return;
                }
                if (result?.paymentStatus === 'PROCESSING' || result?.paymentStatus === 'REFUND_PENDING') {
                    setMode('processing');
                    setMessage(result.message || 'Stripe is still processing this payment.');
                    return;
                }
                const secret = result?.credentials?.client_secret;
                if (!secret) throw new Error(result?.message || 'A payment session is not available for this order.');
                setClientSecret(secret);
                setMode('ready');
            })
            .catch(error => {
                if (!active) return;
                const response = error?.response?.data;
                const status = response?.paymentStatus;
                setMode(status === 'EXPIRED' || error?.response?.status === 410 ? 'expired' : 'error');
                setMessage(response?.message || formatApiError(error, 'This order cannot be paid right now.'));
            });
        return () => { active = false; };
    }, [orderId]);

    return (
        <main className="mx-auto flex min-h-[60vh] max-w-xl flex-col justify-center px-4 py-12">
            <section className="rounded-2xl border border-gray-200 p-6 shadow-sm sm:p-8">
                {mode === 'loading' ? (
                    <p role="status" className="text-center text-gray-600">Checking this order's payment session…</p>
                ) : mode === 'ready' ? (
                    <>
                        <h1 className="text-2xl font-bold">Retry payment</h1>
                        <p className="mt-2 text-sm text-gray-600">This uses the existing order and reserved items. No second order will be created.</p>
                        <PaymentPage clientSecret={clientSecret} />
                    </>
                ) : (
                    <>
                        <h1 className="text-2xl font-bold">{mode === 'processing' ? 'Payment processing' : mode === 'expired' ? 'Payment window expired' : 'Payment could not be resumed'}</h1>
                        <p role="status" className="mt-3 text-gray-700">{message}</p>
                        <p className="mt-2 text-sm text-gray-600">Your order will show its verified payment state in My Orders.</p>
                    </>
                )}
                <div className="mt-6 flex flex-wrap gap-4">
                    <Link to={`/account-details/orders?order=${encodeURIComponent(orderId)}`} className="font-medium underline underline-offset-4">View My Orders</Link>
                    <Link to="/products" className="text-gray-600 underline underline-offset-4">Continue shopping</Link>
                </div>
            </section>
        </main>
    );
};

export default RetryPayment;
