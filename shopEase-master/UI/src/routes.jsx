import { lazy, Suspense } from 'react';
import { createBrowserRouter } from 'react-router-dom';
import Shop from './Shop';
import ShopApplicationWrapper from './pages/ShopApplicationWrapper';
import ProductListPage from './pages/ProductListPage/ProductListPage';
import CategoryProductsPage from './pages/ProductListPage/CategoryProductsPage';
import ProductDetails from './pages/ProductDetailPage/ProductDetails';
import { loadProductBySlug } from './routes/products';
import AuthenticationWrapper from './pages/AuthenticationWrapper';
import Login from './pages/Login/Login';
import Register from './pages/Register/Register';
import OAuth2LoginCallback from './pages/OAuth2LoginCallback';
import ForgotPassword from './pages/Password/ForgotPassword';
import ResetPassword from './pages/Password/ResetPassword';
import Cart from './pages/Cart/Cart';
import Account from './pages/Account/Account';
import ProtectedRoute from './components/ProtectedRoute/ProtectedRoute';
import Checkout from './pages/Checkout/Checkout';
import RetryPayment from './pages/RetryPayment/RetryPayment';
import ConfirmPayment from './pages/ConfirmPayment/ConfirmPayment';
import OrderConfirmed from './pages/OrderConfirmed/OrderConfirmed';
import Profile from './pages/Account/Profile';
import Orders from './pages/Account/Orders';
import Settings from './pages/Account/Settings';
import AdminRoute from './components/ProtectedRoute/AdminRoute';
import Unauthorized from './pages/Unauthorized';
import NotFound from './pages/NotFound';

const AdminPanel = lazy(() => import('./pages/AdminPanel/AdminPanel').then(module => ({ default: module.AdminPanel })));

export const router = createBrowserRouter([
    {
        path: '/',
        element: <ShopApplicationWrapper />,
        children: [
            { index: true, element: <Shop /> },
            { path: 'products', element: <ProductListPage /> },
            { path: 'search', element: <ProductListPage /> },
            { path: 'category/:categoryType', element: <CategoryProductsPage /> },
            { path: 'women', element: <ProductListPage categoryType="WOMEN" /> },
            { path: 'men', element: <ProductListPage categoryType="MEN" /> },
            { path: 'product/:slug', loader: loadProductBySlug, element: <ProductDetails /> },
            { path: 'cart-items', element: <Cart /> },
            {
                path: 'account-details',
                element: <ProtectedRoute><Account /></ProtectedRoute>,
                children: [
                    { path: 'profile', element: <ProtectedRoute><Profile /></ProtectedRoute> },
                    { path: 'orders', element: <ProtectedRoute><Orders /></ProtectedRoute> },
                    { path: 'settings', element: <ProtectedRoute><Settings /></ProtectedRoute> }
                ]
            },
            { path: 'checkout', element: <ProtectedRoute><Checkout /></ProtectedRoute> },
            { path: 'retry-payment/:orderId', element: <ProtectedRoute><RetryPayment /></ProtectedRoute> },
            { path: 'orderConfirmed', element: <ProtectedRoute><OrderConfirmed /></ProtectedRoute> },
            { path: 'confirmPayment', element: <ConfirmPayment /> },
            { path: 'unauthorized', element: <Unauthorized /> },
            { path: '*', element: <NotFound /> }
        ]
    },
    {
        path: '/v1',
        element: <AuthenticationWrapper />,
        children: [
            { path: 'login', element: <Login /> },
            { path: 'register', element: <Register /> },
            { path: 'forgot-password', element: <ForgotPassword /> }
        ]
    },
    {
        path: '/reset-password',
        element: <AuthenticationWrapper />,
        children: [{ index: true, element: <ResetPassword /> }]
    },
    {
        path: '/oauth2/callback',
        element: <AuthenticationWrapper />,
        children: [{ index: true, element: <OAuth2LoginCallback /> }]
    },
    {
        path: '/admin/*',
        element: <AdminRoute><Suspense fallback={<div role="status" className="p-8 text-center text-sm text-gray-600">Loading administration…</div>}><AdminPanel /></Suspense></AdminRoute>
    }
]);
