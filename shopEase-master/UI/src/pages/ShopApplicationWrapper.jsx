import { useEffect, useState } from 'react';
import { Outlet } from 'react-router-dom';
import { useDispatch, useSelector } from 'react-redux';
import Navigation from '../components/Navigation/Navigation';
import Spinner from '../components/Spinner/Spinner';
import Footer from '../components/Footer/Footer';
import content from './data/content.json';
import { fetchCategories } from '../api/fetchCategories';
import { loadCategories } from '../store/features/category';
import { setLoading } from '../store/features/common';

const ShopApplicationWrapper = () => {
    const isLoading = useSelector(
        state => state?.commonState?.loading
    );

    const dispatch = useDispatch();
    const [categoryError, setCategoryError] = useState('');

    useEffect(() => {
        let active = true;

        dispatch(setLoading(true));

        fetchCategories()
            .then(categories => {
                if (active) {
                    dispatch(loadCategories(categories));
                }
            })
            .catch(() => {
                if (active) {
                    setCategoryError(
                        'Some category links may be unavailable right now.'
                    );
                }
            })
            .finally(() => {
                if (active) {
                    dispatch(setLoading(false));
                }
            });

        return () => {
            active = false;
        };
    }, [dispatch]);

    return (
        <div className="min-h-screen overflow-x-clip bg-white text-gray-950">
            <Navigation />

            {categoryError && (
                <p
                    role="status"
                    className="bg-amber-50 px-4 py-2 text-center text-sm text-amber-900"
                >
                    {categoryError}
                </p>
            )}

            <Outlet />

            <Footer content={content?.footer} />

            {isLoading && <Spinner />}
        </div>
    );
};

export default ShopApplicationWrapper;