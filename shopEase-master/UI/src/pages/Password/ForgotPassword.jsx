import { useState } from 'react';
import { Link } from 'react-router-dom';
import { forgotPasswordAPI } from '../../api/authentication';
import { formatApiError } from '../../utils/format';

const ForgotPassword = () => {
    const [email, setEmail] = useState('');
    const [error, setError] = useState('');
    const [submitted, setSubmitted] = useState(false);
    const [isSubmitting, setIsSubmitting] = useState(false);

    const onSubmit = async event => {
        event.preventDefault();
        setError('');
        setIsSubmitting(true);
        try {
            await forgotPasswordAPI({ email: email.trim() });
            setSubmitted(true);
        } catch (requestError) {
            setError(formatApiError(requestError, 'Unable to request a password reset.'));
        } finally {
            setIsSubmitting(false);
        }
    };

    return (
        <main className="mx-auto w-full max-w-lg px-6 py-10">
            <h1 className="text-3xl font-bold">Reset your password</h1>
            <p className="mt-2 text-gray-600">Enter the email address on your account. If it is eligible, we’ll send a reset link.</p>
            {submitted ? (
                <div role="status" className="mt-6 rounded border border-green-200 bg-green-50 p-4 text-green-800">
                    If an eligible account exists, a password reset link will be sent.
                </div>
            ) : (
                <form onSubmit={onSubmit} className="mt-6 space-y-4">
                    <label className="block font-medium" htmlFor="forgot-email">Email address</label>
                    <input id="forgot-email" name="email" type="email" autoComplete="email" required maxLength={254}
                        value={email} onChange={event => setEmail(event.target.value)}
                        className="h-12 w-full rounded border border-gray-400 px-3" />
                    {error && <p role="alert" className="text-sm text-red-700">{error}</p>}
                    <button type="submit" disabled={isSubmitting} className="h-12 w-full rounded bg-black text-white disabled:opacity-50">
                        {isSubmitting ? 'Sending…' : 'Send reset link'}
                    </button>
                </form>
            )}
            <Link className="mt-6 inline-block underline" to="/v1/login">Return to sign in</Link>
        </main>
    );
};

export default ForgotPassword;
