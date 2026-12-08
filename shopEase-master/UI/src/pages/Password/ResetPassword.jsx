import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { resetPasswordAPI } from '../../api/authentication';
import { formatApiError } from '../../utils/format';

const ResetPassword = () => {
    const navigate = useNavigate();
    const [token] = useState(() => new URLSearchParams(window.location.search).get('token') ?? '');
    const [values, setValues] = useState({ newPassword: '', confirmPassword: '' });
    const [error, setError] = useState('');
    const [isSubmitting, setIsSubmitting] = useState(false);

    useEffect(() => {
        if (window.location.search) {
            window.history.replaceState({}, document.title, `${window.location.pathname}${window.location.hash}`);
        }
    }, []);

    const onSubmit = async event => {
        event.preventDefault();
        setError('');
        if (!token) {
            setError('This reset link is invalid or has expired. Request a new one to continue.');
            return;
        }
        if (values.newPassword.length < 15) {
            setError('Use at least 15 characters for your new password.');
            return;
        }
        if (new TextEncoder().encode(values.newPassword).length > 72) {
            setError('Your password must be no more than 72 UTF-8 bytes.');
            return;
        }
        if (values.newPassword !== values.confirmPassword) {
            setError('The passwords do not match.');
            return;
        }

        setIsSubmitting(true);
        try {
            await resetPasswordAPI({ token, ...values });
            navigate('/v1/login', { replace: true, state: { notice: 'Your password was reset. Sign in with your new password.' } });
        } catch (requestError) {
            setError(formatApiError(requestError, 'This reset link may be invalid, expired, or already used.'));
        } finally {
            setIsSubmitting(false);
        }
    };

    return (
        <main className="mx-auto w-full max-w-lg px-6 py-10">
            <h1 className="text-3xl font-bold">Choose a new password</h1>
            <p className="mt-2 text-gray-600">Use at least 15 characters. The reset link can only be used once.</p>
            <form onSubmit={onSubmit} className="mt-6 space-y-4">
                <label className="block font-medium" htmlFor="new-password">New password</label>
                <input id="new-password" type="password" autoComplete="new-password" required
                    value={values.newPassword} onChange={event => setValues({ ...values, newPassword: event.target.value })}
                    className="h-12 w-full rounded border border-gray-400 px-3" />
                <label className="block font-medium" htmlFor="confirm-password">Confirm password</label>
                <input id="confirm-password" type="password" autoComplete="new-password" required
                    value={values.confirmPassword} onChange={event => setValues({ ...values, confirmPassword: event.target.value })}
                    className="h-12 w-full rounded border border-gray-400 px-3" />
                {error && <p role="alert" className="text-sm text-red-700">{error}</p>}
                <button type="submit" disabled={isSubmitting} className="h-12 w-full rounded bg-black text-white disabled:opacity-50">
                    {isSubmitting ? 'Updating…' : 'Update password'}
                </button>
            </form>
            <Link className="mt-6 inline-block underline" to="/v1/login">Return to sign in</Link>
        </main>
    );
};

export default ResetPassword;
