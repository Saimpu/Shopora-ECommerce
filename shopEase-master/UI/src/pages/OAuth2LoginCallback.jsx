import { useEffect, useRef, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useDispatch } from 'react-redux';
import GoogleSignIn from '../components/Buttons/GoogleSignIn';
import { exchangeOAuth2CodeAPI } from '../api/authentication';
import { fetchUserDetails } from '../api/userInfo';
import { clearCart, syncCartOwner } from '../store/actions/cartAction';
import { clearUserInfo, loadUserInfo } from '../store/features/user';
import { formatApiError } from '../utils/format';
import { logOut, saveToken } from '../utils/jwt-helper';

const oauthErrorMessages = {
    access_denied: 'Google sign-in was cancelled. You can try again or sign in with your email and password.',
    account_inactive: 'This ShopEase account is not active. Contact ShopEase support for help.',
    account_provider_mismatch: 'This Google account could not be securely linked to your ShopEase account. Sign in with your existing method or contact ShopEase support.',
    authorization_code_invalid: 'This Google sign-in link has expired or was already used. Please start again.',
    email_unverified: 'Google could not verify this email address. Choose a verified Google account or sign in another way.',
    google_auth_failed: 'Google sign-in could not be completed. Please try again.',
    session_expired: 'Your Google sign-in session expired. Please try again.'
};

const OAuth2LoginCallback = () => {
    const [isProcessing, setIsProcessing] = useState(true);
    const [error, setError] = useState('');
    const started = useRef(false);
    const dispatch = useDispatch();
    const navigate = useNavigate();

    useEffect(() => {
        if (started.current) return;
        started.current = true;

        const params = new URLSearchParams(window.location.search);
        const code = params.get('code');
        const providerError = params.get('error');

        // Remove even unknown parameters immediately; JWT query parameters are
        // never accepted by this callback.
        if (window.location.search || window.location.hash) {
            window.history.replaceState({}, document.title, window.location.pathname);
        }

        if (providerError) {
            setError(oauthErrorMessages[providerError] || oauthErrorMessages.google_auth_failed);
            setIsProcessing(false);
            return;
        }

        if (!code || code.length > 256) {
            setError('The Google sign-in code is missing or invalid. Please start again.');
            setIsProcessing(false);
            return;
        }

        let tokenStored = false;
        (async () => {
            try {
                const response = await exchangeOAuth2CodeAPI(code);
                if (typeof response?.token !== 'string' || !response.token.trim()) {
                    throw new Error('ShopEase did not return a sign-in token. Please try again.');
                }

                saveToken(response.token);
                tokenStored = true;

                const profile = await fetchUserDetails();
                if (!profile?.id) {
                    throw new Error('Your account profile could not be loaded. Please try again.');
                }

                dispatch(syncCartOwner(profile.id));
                dispatch(loadUserInfo(profile));
                navigate('/', { replace: true });
            } catch (requestError) {
                if (tokenStored) {
                    logOut();
                    dispatch(clearUserInfo());
                    dispatch(clearCart());
                }
                setError(formatApiError(requestError, 'Google sign-in could not be completed. Please try again.'));
                setIsProcessing(false);
            }
        })();
    }, [dispatch, navigate]);

    return (
        <main className="mx-auto flex min-h-[45vh] max-w-xl flex-col items-center justify-center px-5 py-12 text-center">
            {isProcessing ? (
                <div role="status" aria-live="polite">
                    <span className="mx-auto block h-8 w-8 animate-spin rounded-full border-2 border-gray-300 border-t-black" aria-hidden="true" />
                    <p className="mt-4 text-gray-700">Completing Google sign-in…</p>
                </div>
            ) : (
                <>
                    <h1 className="text-2xl font-bold">Google sign-in needs attention</h1>
                    <p role="alert" className="mt-3 text-gray-700">{error}</p>
                    <div className="mt-6 w-full max-w-sm space-y-4">
                        <GoogleSignIn />
                        <Link to="/v1/login" className="inline-flex min-h-11 items-center justify-center rounded px-4 text-gray-700 underline underline-offset-4 hover:text-black">
                            Return to email sign-in
                        </Link>
                    </div>
                </>
            )}
        </main>
    );
};

export default OAuth2LoginCallback;
