import { useState } from 'react';
import { Link, NavLink, Outlet } from 'react-router-dom';
import { useDispatch, useSelector } from 'react-redux';
import { fetchUserDetails } from '../../api/userInfo';
import { setLoading } from '../../store/features/common';
import { loadUserInfo, selectAuthReady, selectIsUserAdmin, selectUserInfo } from '../../store/features/user';
import { formatApiError } from '../../utils/format';

const Account = () => {
    const dispatch = useDispatch();
    const userInfo = useSelector(selectUserInfo);
    const isAdmin = useSelector(selectIsUserAdmin);
    const authReady = useSelector(selectAuthReady);
    const [error, setError] = useState('');
    const [isRetrying, setIsRetrying] = useState(false);

    const retryProfile = async () => {
        setError('');
        setIsRetrying(true);
        dispatch(setLoading(true));
        try {
            dispatch(loadUserInfo(await fetchUserDetails()));
        } catch (requestError) {
            setError(formatApiError(requestError, 'Profile details could not be loaded.'));
        } finally {
            setIsRetrying(false);
            dispatch(setLoading(false));
        }
    };

    if (!authReady) return <p role="status" className="mx-auto max-w-6xl px-5 py-10 text-gray-600">Loading your account…</p>;
    if (!userInfo?.email) return (
        <main className="mx-auto max-w-xl px-5 py-12 text-center">
            <h1 className="text-2xl font-bold">Account details unavailable</h1>
            <p role="alert" className="mt-3 text-gray-600">{error || 'We could not load your account details.'}</p>
            <button type="button" onClick={retryProfile} disabled={isRetrying} className="mt-5 rounded-full bg-black px-5 py-3 text-white disabled:opacity-50">{isRetrying ? 'Retrying…' : 'Try again'}</button>
        </main>
    );

    const navClass = ({ isActive }) => isActive
        ? 'rounded-lg bg-gray-950 px-4 py-3 text-sm font-medium text-white'
        : 'rounded-lg bg-gray-100 px-4 py-3 text-sm font-medium text-gray-700 hover:bg-gray-200';

    return (
        <main className="mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:px-8">
            <div className="mb-6 flex flex-wrap items-center justify-between gap-3">
                <div><h1 className="text-2xl font-bold">Hello, {userInfo.firstName}</h1><p className="mt-1 text-gray-600">Manage your account and orders.</p></div>
                {isAdmin && <Link to="/admin" className="rounded-full border px-4 py-2 text-sm hover:bg-gray-50">Open admin</Link>}
            </div>
            <div className="grid gap-5 md:grid-cols-[200px_1fr] lg:grid-cols-[230px_1fr]">
                <nav aria-label="Account navigation" className="flex gap-2 overflow-x-auto pb-1 md:flex-col">
                    <NavLink to="/account-details/profile" className={navClass}>Profile</NavLink>
                    <NavLink to="/account-details/orders" className={navClass}>Orders</NavLink>
                    <NavLink to="/account-details/settings" className={navClass}>Settings</NavLink>
                </nav>
                <div className="min-w-0 rounded-xl border p-4 sm:p-6"><Outlet /></div>
            </div>
        </main>
    );
};

export default Account;
