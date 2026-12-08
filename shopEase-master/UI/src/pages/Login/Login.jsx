import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { useDispatch } from 'react-redux';
import GoogleSignIn from '../../components/Buttons/GoogleSignIn';
import { loginAPI } from '../../api/authentication';
import { fetchUserDetails } from '../../api/userInfo';
import { setLoading } from '../../store/features/common';
import { clearUserInfo, loadUserInfo } from '../../store/features/user';
import { logOut, saveToken } from '../../utils/jwt-helper';
import { formatApiError } from '../../utils/format';
import { syncCartOwner } from '../../store/actions/cartAction';

const Login = () => {
    const [values, setValues] = useState({ userName: '', password: '' });
    const [error, setError] = useState('');
    const [isProcessing, setIsProcessing] = useState(false);
    const [showPassword, setShowPassword] = useState(false);
    const dispatch = useDispatch();
    const navigate = useNavigate();
    const location = useLocation();

    const onChange = event => setValues(previous => ({ ...previous, [event.target.name]: event.target.value }));

    const onSubmit = async event => {
        event.preventDefault();
        if (isProcessing) return;
        setError('');
        setIsProcessing(true);
        dispatch(setLoading(true));
        try {
            const response = await loginAPI({ userName: values.userName.trim(), password: values.password });
            if (!response?.token) throw new Error('The server did not return an authentication token.');
            saveToken(response.token);
            const profile = await fetchUserDetails();
            dispatch(syncCartOwner(profile?.id));
            dispatch(loadUserInfo(profile));
            const previousPage = location.state?.from;
            const redirectPath = previousPage?.pathname
                ? `${previousPage.pathname}${previousPage.search ?? ''}${previousPage.hash ?? ''}`
                : '/';
            navigate(redirectPath, { replace: true });
        } catch (requestError) {
            logOut();
            dispatch(clearUserInfo());
            setError(formatApiError(requestError, 'Login failed. Please try again.'));
        } finally {
            setIsProcessing(false);
            dispatch(setLoading(false));
        }
    };

    return (
        <div className="w-full px-8 py-6 lg:w-[70%]">
            <h1 className="pb-4 pt-4 text-3xl font-bold">Sign in</h1>
            {location.state?.notice && <p role="status" className="mb-4 rounded bg-green-50 p-3 text-green-800">{location.state.notice}</p>}
            <GoogleSignIn />
            <p className="w-full py-2 text-center text-gray-500">OR</p>
            <form onSubmit={onSubmit} className="space-y-4 pt-3">
                <label className="block">Email address
                    <input id="login-email" type="email" name="userName" value={values.userName} onChange={onChange}
                        autoComplete="email" required disabled={isProcessing}
                        className="mt-1 h-12 w-full rounded-md border border-gray-400 p-3" />
                </label>
                <label className="block">Password
                    <div className="relative mt-1">
                        <input id="login-password" type={showPassword ? 'text' : 'password'} name="password" value={values.password} onChange={onChange}
                            autoComplete="current-password" required disabled={isProcessing}
                            className="h-12 w-full rounded-md border border-gray-400 p-3 pr-16" />
                        <button type="button" onClick={() => setShowPassword(value => !value)} className="absolute right-3 top-3 text-sm text-gray-600">
                            {showPassword ? 'Hide' : 'Show'}
                        </button>
                    </div>
                </label>
                <div className="text-right">
                    <Link to="/v1/forgot-password" className="underline text-gray-600 hover:text-black">Forgot password?</Link>
                </div>
                {error && <p role="alert" className="rounded border border-red-200 bg-red-50 p-3 text-sm text-red-700">{error}</p>}
                <button type="submit" disabled={isProcessing} className="h-12 w-full rounded-lg bg-black text-white disabled:cursor-not-allowed disabled:opacity-50">
                    {isProcessing ? 'Signing in…' : 'Sign in'}
                </button>
            </form>
            <Link to="/v1/register" className="mt-4 inline-block underline text-gray-600 hover:text-black">Don’t have an account? Sign up</Link>
        </div>
    );
};

export default Login;
