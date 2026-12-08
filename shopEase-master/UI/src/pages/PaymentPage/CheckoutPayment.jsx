import { useState } from 'react';
import { PaymentElement, useElements, useStripe } from '@stripe/react-stripe-js';

const CheckoutForm = () => {
    const stripe = useStripe();
    const elements = useElements();
    const [error, setError] = useState('');
    const [isProcessing, setIsProcessing] = useState(false);

    const handleSubmit = async event => {
        event.preventDefault();
        if (!stripe || !elements || isProcessing) return;
        setError('');
        setIsProcessing(true);
        try {
            const { error: validationError } = await elements.submit();
            if (validationError) throw validationError;

            const returnUrl = window.location.origin + '/confirmPayment';
            const result = await stripe.confirmPayment({
                elements,
                confirmParams: { return_url: returnUrl },
                redirect: 'if_required'
            });
            if (result.error) throw result.error;

            if (result.paymentIntent?.id) {
                const params = new URLSearchParams({
                    payment_intent: result.paymentIntent.id,
                    redirect_status: result.paymentIntent.status
                });
                window.location.assign(returnUrl + '?' + params.toString());
            }
        } catch (paymentError) {
            setError(paymentError?.message || 'Payment could not be confirmed. You can retry with this same payment session.');
            setIsProcessing(false);
        }
    };

    return (
        <form onSubmit={handleSubmit} className="mt-4 space-y-4">
            <PaymentElement />
            {error && <p role="alert" className="rounded bg-red-50 p-3 text-sm text-red-700">{error}</p>}
            <button type="submit" disabled={!stripe || !elements || isProcessing} className="h-12 w-full rounded-full bg-black font-medium text-white hover:bg-gray-800 disabled:cursor-not-allowed disabled:opacity-50">
                {isProcessing ? 'Processing payment…' : 'Pay securely'}
            </button>
        </form>
    );
};

export default CheckoutForm;
