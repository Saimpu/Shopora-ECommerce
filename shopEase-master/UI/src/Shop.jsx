import HeroSection from './components/HeroSection/HeroSection';
import NewArrivals from './components/Sections/NewArrivals';
import { useSelector } from 'react-redux';
import { Link } from 'react-router-dom';

const Shop = () => {
    const categories = useSelector(state => state?.categoryState?.categories ?? []);

    return (
        <>
            <HeroSection />
            <NewArrivals />
            <section className="mx-auto max-w-7xl px-4 py-10 sm:px-6 lg:px-8" aria-labelledby="category-heading">
                <div className="mb-6 flex items-end justify-between gap-4">
                    <div>
                        <p className="text-sm uppercase tracking-wider text-gray-500">Find your fit</p>
                        <h2 id="category-heading" className="mt-1 text-2xl font-bold sm:text-3xl">Shop by category</h2>
                    </div>
                    <Link to="/products" className="text-sm underline">View all products</Link>
                </div>
                {categories.length ? (
                    <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
                        {categories.map(category => (
                            <Link key={category.id} to={`/category/${encodeURIComponent(category.code)}`} className="group rounded-xl border bg-gray-50 p-6 transition hover:-translate-y-0.5 hover:border-gray-400 hover:shadow-sm">
                                <span className="text-xs uppercase tracking-wider text-gray-500">{category.code}</span>
                                <h3 className="mt-2 text-xl font-semibold group-hover:underline">{category.name}</h3>
                                {category.description && <p className="mt-2 line-clamp-2 text-sm leading-6 text-gray-600">{category.description}</p>}
                                {!!category.categoryTypes?.length && <p className="mt-4 text-sm text-gray-500">{category.categoryTypes.map(type => type.name).join(' · ')}</p>}
                            </Link>
                        ))}
                    </div>
                ) : (
                    <p className="rounded-lg border border-dashed p-8 text-gray-600">Categories will appear here once they are available.</p>
                )}
            </section>
        </>
    );
};

export default Shop;
