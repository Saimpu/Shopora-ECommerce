import Navigation from '../components/Navigation/Navigation';
import { Outlet } from 'react-router-dom';
import BckgImage from '../assets/img/bg-1.png';
import { useSelector } from 'react-redux';
import Spinner from '../components/Spinner/Spinner';
import Footer from '../components/Footer/Footer';
import content from './data/content.json';

const AuthenticationWrapper = () => {
    const isLoading = useSelector(state => state?.commonState?.loading);
    return (
        <div className="min-h-screen bg-white">
            <Navigation variant="auth" />
            <main className="mx-auto grid min-h-[calc(100vh-72px)] max-w-7xl grid-cols-1 items-center gap-8 px-4 py-8 sm:px-6 md:grid-cols-[0.9fr_1.1fr] lg:px-10">
                <div className="hidden overflow-hidden rounded-2xl bg-gray-100 md:block">
                    <img src={BckgImage} className="h-[min(75vh,760px)] w-full object-cover" alt="ShopEase collection" />
                </div>
                <div className="mx-auto w-full max-w-xl min-w-0">
                    <Outlet />
                </div>
            </main>
            <Footer content={content?.footer} />
            {isLoading && <Spinner />}
        </div>
    );
};

export default AuthenticationWrapper;
