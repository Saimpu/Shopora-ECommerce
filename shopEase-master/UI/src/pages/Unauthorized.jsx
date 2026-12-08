import { Link } from 'react-router-dom';

const Unauthorized = () => (
    <main className="mx-auto max-w-xl p-8 text-center">
        <h1 className="text-3xl font-bold">Access denied</h1>
        <p className="mt-3 text-gray-600">Your account does not have permission to open this page.</p>
        <Link className="mt-6 inline-block rounded bg-black px-5 py-3 text-white" to="/">Return to ShopEase</Link>
    </main>
);

export default Unauthorized;
