import { Link } from 'react-router-dom';

const NotFound = () => (
    <main className="mx-auto flex min-h-[55vh] max-w-xl flex-col items-center justify-center px-5 text-center">
        <p className="text-sm font-semibold uppercase tracking-widest text-gray-500">404</p>
        <h1 className="mt-2 text-3xl font-bold">That page isn’t here</h1>
        <p className="mt-3 text-gray-600">The link may be outdated, or the page may have moved.</p>
        <Link to="/" className="mt-6 rounded-full bg-black px-6 py-3 text-white">Back to ShopEase</Link>
    </main>
);

export default NotFound;
