import React from 'react';

import {
    Navigate,
    useLocation
} from 'react-router-dom';

import {
    isTokenValid
} from '../../utils/jwt-helper';

const ProtectedRoute = ({ children }) => {

    const location = useLocation();

    if (!isTokenValid()) {

        return (
            <Navigate
                to="/v1/login"
                replace
                state={{ from: location }}
            />
        );
    }

    return children;
};

export default ProtectedRoute;