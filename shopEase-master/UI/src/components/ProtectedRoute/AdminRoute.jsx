import { Navigate, useLocation } from 'react-router-dom';
import { useSelector } from 'react-redux';
import { selectAuthReady, selectIsUserAdmin } from '../../store/features/user';
import { isTokenValid } from '../../utils/jwt-helper';

const AdminRoute = ({ children }) => {
    const location = useLocation();
    const authReady = useSelector(selectAuthReady);
    const isAdmin = useSelector(selectIsUserAdmin);

    if (!isTokenValid()) {
        return <Navigate to="/v1/login" replace state={{ from: location }} />;
    }

    if (!authReady) {
        return <div role="status" className="p-8 text-center">Checking administrator access…</div>;
    }

    if (!isAdmin) return <Navigate to="/unauthorized" replace />;
    return children;
};

export default AdminRoute;
