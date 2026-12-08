import { useState } from 'react';
import { Link } from 'react-router-dom';
import { verifyAPI } from '../../api/authentication';
import { formatApiError } from '../../utils/format';

const VerifyCode = ({ email }) => {
    const [code, setCode] = useState('');
    const [error, setError] = useState('');
    const [message, setMessage] = useState('');
    const [isSubmitting, setIsSubmitting] = useState(false);

    const onSubmit = async event => {
        event.preventDefault();
        setError('');
        setIsSubmitting(true);
        try {
            await verifyAPI({ userName: email, code: code.trim() });
            setMessage('Your email has been verified. You can now sign in.');
        } catch (requestError) {
            setError(formatApiError(requestError, 'The verification code is incorrect or has expired.'));
        } finally {
            setIsSubmitting(false);
        }
    };

    return (
        <section className="w-full px-8 py-8 lg:w-[70%]">
            {!message ? (
                <>
                    <h1 className="text-2xl font-bold">Verify your email</h1>
                    <p className="mt-3 text-gray-600">Enter the 6-digit code sent to <strong>{email}</strong>.</p>
                    <form onSubmit={onSubmit} className="mt-5 flex flex-col gap-4">
                        <label htmlFor="verification-code">Verification code</label>
                        <input id="verification-code" type="text" inputMode="numeric" autoComplete="one-time-code"
                            name="code" value={code} maxLength={6} pattern="[0-9]{6}" onChange={event => setCode(event.target.value.replace(/\D/g, ''))}
                            className="h-12 rounded border border-gray-400 p-3" required />
                        {error && <p role="alert" className="text-sm text-red-700">{error}</p>}
                        <button type="submit" disabled={isSubmitting} className="h-12 rounded bg-black text-white disabled:opacity-50">
                            {isSubmitting ? 'Verifying…' : 'Verify email'}
                        </button>
                    </form>
                </>
            ) : (
                <div role="status" className="space-y-4">
                    <p className="text-lg">{message}</p>
                    <Link className="underline" to="/v1/login">Continue to sign in</Link>
                </div>
            )}
        </section>
    );
};

export default VerifyCode;
