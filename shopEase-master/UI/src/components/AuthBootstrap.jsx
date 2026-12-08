import { useEffect } from 'react';
import { useDispatch } from 'react-redux';
import { fetchUserDetails } from '../api/userInfo';
import { clearUserInfo, loadUserInfo, setAuthReady } from '../store/features/user';
import { clearCart, syncCartOwner } from '../store/actions/cartAction';
import { getToken, isTokenValid, logOut } from '../utils/jwt-helper';

const AuthBootstrap = ({ children }) => {
    const dispatch = useDispatch();

    useEffect(() => {
        let active = true;
        const clearSession = () => {
            dispatch(clearUserInfo());
            dispatch(clearCart());
        };
        window.addEventListener('shopease:auth-expired', clearSession);

        if (!getToken() || !isTokenValid()) {
            if (getToken()) dispatch(clearCart());
            logOut();
            dispatch(clearUserInfo());
        } else {
            dispatch(setAuthReady(false));
            fetchUserDetails()
                .then(profile => {
                    if (active) {
                        dispatch(syncCartOwner(profile?.id));
                        dispatch(loadUserInfo(profile));
                    }
                })
                .catch(() => {
                    if (active) dispatch(setAuthReady(true));
                });
        }

        return () => {
            active = false;
            window.removeEventListener('shopease:auth-expired', clearSession);
        };
    }, [dispatch]);

    return children;
};

export default AuthBootstrap;
