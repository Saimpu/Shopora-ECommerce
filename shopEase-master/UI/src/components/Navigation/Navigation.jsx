import { useEffect, useState } from 'react';
import { Link, NavLink, useLocation, useNavigate } from 'react-router-dom';
import { useDispatch, useSelector } from 'react-redux';
import { CartIcon } from '../common/CartIcon';
import { countCartItems } from '../../store/features/cart';
import { selectIsUserAdmin, selectUserInfo, clearUserInfo } from '../../store/features/user';
import { clearCart } from '../../store/actions/cartAction';
import { logOut, isTokenValid } from '../../utils/jwt-helper';
import './Navigation.css';

const Navigation = ({ variant = 'default' }) => {
    const cartCount = useSelector(countCartItems);
    const categories = useSelector(state => state?.categoryState?.categories ?? []);
    const userInfo = useSelector(selectUserInfo);
    const isAdmin = useSelector(selectIsUserAdmin);
    const dispatch = useDispatch();
    const navigate = useNavigate();
    const location = useLocation();
    const [menuOpen, setMenuOpen] = useState(false);
    const [search, setSearch] = useState('');
    const authenticated = isTokenValid() && Boolean(userInfo?.email);

    useEffect(() => setMenuOpen(false), [location.pathname]);

    const submitSearch = event => {
        event.preventDefault();
        const term = search.trim();
        navigate(term ? `/search?q=${encodeURIComponent(term)}` : '/products');
        setMenuOpen(false);
    };

    const signOut = () => {
        logOut();
        dispatch(clearUserInfo());
        dispatch(clearCart());
        navigate('/', { replace: true });
        setMenuOpen(false);
    };

    const categoryLinks = categories.map(category => (
        <NavLink key={category.id} to={`/category/${encodeURIComponent(category.code)}`} className={({ isActive }) => isActive ? 'active-link' : 'nav-link'}>
            {category.name}
        </NavLink>
    ));

    return (
        <header className="sticky top-0 z-40 border-b border-gray-200 bg-white/95 backdrop-blur">
            <nav aria-label="Main navigation" className="mx-auto max-w-[1600px] px-4 py-3 sm:px-6 lg:px-8">
                <div className="flex min-h-12 items-center justify-between gap-3">
                    <Link to="/" className="shrink-0 text-2xl font-bold tracking-tight text-gray-950 sm:text-3xl">ShopEase</Link>

                    {variant === 'default' && (
                        <>
                            <div className="hidden items-center gap-5 lg:flex">{categoryLinks}</div>
                            <form onSubmit={submitSearch} className="hidden max-w-sm flex-1 items-center overflow-hidden rounded-full border border-gray-300 bg-gray-50 xl:flex" role="search">
                                <label htmlFor="site-search" className="sr-only">Search products</label>
                                <input id="site-search" type="search" value={search} onChange={event => setSearch(event.target.value)} placeholder="Search products" className="h-10 min-w-0 flex-1 bg-transparent px-4 outline-none" />
                                <button className="h-10 px-4 text-sm font-medium hover:bg-gray-100" type="submit">Search</button>
                            </form>
                        </>
                    )}

                    <div className="flex shrink-0 items-center gap-3 sm:gap-4">
                        {variant === 'auth' ? (
                            <div className="flex items-center gap-2 text-sm">
                                <Link to="/v1/login" className="rounded-full border px-4 py-2 hover:bg-gray-50">Sign in</Link>
                                <Link to="/v1/register" className="rounded-full bg-black px-4 py-2 text-white hover:bg-gray-800">Join</Link>
                            </div>
                        ) : (
                            <>
                                {authenticated ? (
                                    <div className="hidden items-center gap-3 sm:flex">
                                        <Link to="/account-details/profile" className="text-sm hover:underline">{userInfo.firstName || 'Account'}</Link>
                                        {isAdmin && <Link to="/admin" className="text-sm hover:underline">Admin</Link>}
                                        <button type="button" onClick={signOut} className="text-sm text-gray-600 hover:text-black">Sign out</button>
                                    </div>
                                ) : <Link to="/v1/login" className="hidden text-sm hover:underline sm:block">Sign in</Link>}
                                <Link to="/cart-items" aria-label={`Shopping cart, ${cartCount} items`} className="relative flex h-10 w-10 items-center justify-center rounded-full hover:bg-gray-100">
                                    <CartIcon />
                                    {cartCount > 0 && <span className="absolute -right-1 -top-1 flex h-5 min-w-5 items-center justify-center rounded-full bg-black px-1 text-xs text-white">{cartCount}</span>}
                                </Link>
                                <button type="button" onClick={() => setMenuOpen(open => !open)} aria-label={menuOpen ? 'Close menu' : 'Open menu'} aria-expanded={menuOpen} className="flex h-10 w-10 items-center justify-center rounded-full border border-gray-300 lg:hidden">
                                    <span className="text-xl leading-none">{menuOpen ? '×' : '☰'}</span>
                                </button>
                            </>
                        )}
                    </div>
                </div>

                {variant === 'default' && (
                    <div className="mt-3 hidden items-center justify-between gap-6 lg:flex xl:hidden">
                        <div className="flex min-w-0 gap-5 overflow-x-auto">{categoryLinks}</div>
                        <form onSubmit={submitSearch} className="flex w-72 shrink-0 items-center overflow-hidden rounded-full border border-gray-300 bg-gray-50" role="search">
                            <label htmlFor="site-search-tablet" className="sr-only">Search products</label>
                            <input id="site-search-tablet" type="search" value={search} onChange={event => setSearch(event.target.value)} placeholder="Search products" className="h-9 min-w-0 flex-1 bg-transparent px-4 outline-none" />
                            <button className="h-9 px-3 text-sm hover:bg-gray-100" type="submit">Search</button>
                        </form>
                    </div>
                )}

                {variant === 'default' && menuOpen && (
                    <div className="mt-3 space-y-3 border-t pt-3 lg:hidden">
                        <form onSubmit={submitSearch} className="flex items-center overflow-hidden rounded-full border border-gray-300 bg-gray-50" role="search">
                            <label htmlFor="site-search-mobile" className="sr-only">Search products</label>
                            <input id="site-search-mobile" type="search" value={search} onChange={event => setSearch(event.target.value)} placeholder="Search products" className="h-11 min-w-0 flex-1 bg-transparent px-4 outline-none" />
                            <button className="h-11 px-4 text-sm font-medium" type="submit">Search</button>
                        </form>
                        <div className="flex flex-wrap gap-x-5 gap-y-3">{categoryLinks}</div>
                        <div className="flex flex-wrap gap-4 border-t pt-3 text-sm">
                            {authenticated ? <>
                                <Link to="/account-details/profile">My account</Link>
                                <Link to="/account-details/orders">My orders</Link>
                                {isAdmin && <Link to="/admin">Admin</Link>}
                                <button type="button" onClick={signOut}>Sign out</button>
                            </> : <Link to="/v1/login">Sign in / Create account</Link>}
                        </div>
                    </div>
                )}
            </nav>
        </header>
    );
};

export default Navigation;
