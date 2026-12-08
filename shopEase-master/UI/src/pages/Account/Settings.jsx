import { useState } from 'react';
import { useDispatch } from 'react-redux';
import { useNavigate } from 'react-router-dom';
import { changePasswordAPI } from '../../api/authentication';
import { setLoading } from '../../store/features/common';
import { clearUserInfo } from '../../store/features/user';
import { logOut } from '../../utils/jwt-helper';
import { formatApiError } from '../../utils/format';
import { clearCart } from '../../store/actions/cartAction';

const Settings = () => {
    const [values, setValues] = useState({ currentPassword: '', newPassword: '', confirmPassword: '' });
    const [error, setError] = useState('');
    const [isSaving, setIsSaving] = useState(false);
    const [isChangingPassword, setIsChangingPassword] = useState(false);
    const navigate = useNavigate();
    const dispatch = useDispatch();

    const onChange = event => setValues(previous => ({ ...previous, [event.target.name]: event.target.value }));

    const onChangePassword = async event => {
        event.preventDefault();
        setError('');
        if (values.newPassword.length < 15) {
            setError('Use at least 15 characters for your new password.');
            return;
        }
        if (new TextEncoder().encode(values.newPassword).length > 72) {
            setError('Your password must be no more than 72 UTF-8 bytes.');
            return;
        }
        if (values.newPassword !== values.confirmPassword) {
            setError('The new passwords do not match.');
            return;
        }

        setIsSaving(true);
        dispatch(setLoading(true));
        try {
            await changePasswordAPI(values);
            logOut();
            dispatch(clearUserInfo());
            dispatch(clearCart());
            navigate('/v1/login', { replace: true, state: { notice: 'Your password changed. Sign in again with the new password.' } });
        } catch (requestError) {
            setError(formatApiError(requestError, 'Password could not be changed.'));
        } finally {
            setIsSaving(false);
            dispatch(setLoading(false));
        }
    };

    const onLogOut = () => {
        logOut();
        dispatch(clearUserInfo());
        dispatch(clearCart());
        navigate('/', { replace: true });
    };

    return (
        <section className="max-w-xl">
            <h1 className="text-2xl font-semibold">Account settings</h1>
            <button type="button" onClick={() => { setIsChangingPassword(value => !value); setError(''); }} className="mt-4 underline">
                {isChangingPassword ? 'Cancel password change' : 'Change password'}
            </button>
            {isChangingPassword && (
                <form onSubmit={onChangePassword} className="mt-4 space-y-3">
                    <label className="block">Current password
                        <input type="password" name="currentPassword" value={values.currentPassword} onChange={onChange} autoComplete="current-password" required className="mt-1 h-11 w-full rounded border p-2" />
                    </label>
                    <label className="block">New password <span className="text-sm text-gray-500">(at least 15 characters)</span>
                        <input type="password" name="newPassword" value={values.newPassword} onChange={onChange} autoComplete="new-password" required className="mt-1 h-11 w-full rounded border p-2" />
                    </label>
                    <label className="block">Confirm new password
                        <input type="password" name="confirmPassword" value={values.confirmPassword} onChange={onChange} autoComplete="new-password" required className="mt-1 h-11 w-full rounded border p-2" />
                    </label>
                    {error && <p role="alert" className="text-sm text-red-700">{error}</p>}
                    <button type="submit" disabled={isSaving} className="rounded bg-black px-5 py-3 text-white disabled:opacity-50">{isSaving ? 'Updating…' : 'Update password'}</button>
                </form>
            )}
            <div className="mt-8 border-t pt-5">
                <button onClick={onLogOut} className="h-12 rounded bg-black px-6 text-white hover:bg-gray-800">Sign out</button>
            </div>
        </section>
    );
};

export default Settings;
