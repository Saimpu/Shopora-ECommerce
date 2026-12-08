import { Elements } from '@stripe/react-stripe-js';
import { loadStripe } from '@stripe/stripe-js';
import CheckoutForm from './CheckoutPayment';

const publishableKey = import.meta.env.VITE_STRIPE_PUBLIC_KEY;
const stripePromise = publishableKey ? loadStripe(publishableKey) : null;

const PaymentPage = ({ clientSecret }) => {
    if (!stripePromise) {
        return <p role="alert" className="mt-4 rounded bg-amber-50 p-4 text-amber-900">Online payments are not configured. Add the Stripe publishable key to the frontend environment to continue.</p>;
    }
    if (!clientSecret) {
        return <p role="alert" className="mt-4 text-red-700">The backend did not return a payment session.</p>;
    }

    return (
        <div className="mt-5 rounded-xl border p-4 sm:p-6">
            <h2 className="text-lg font-semibold">Secure online payment</h2>
            <p className="mt-1 text-sm text-gray-600">The amount is calculated by ShopEase when the order is created.</p>
            <Elements key={clientSecret} stripe={stripePromise} options={{ clientSecret, appearance: { theme: 'stripe' } }}>
                <CheckoutForm />
            </Elements>
        </div>
    );
};

export default PaymentPage;
