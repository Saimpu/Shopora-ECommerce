const ProductSkeleton = () => (
    <div role="status" aria-label="Loading products" className="grid grid-cols-1 gap-6 sm:grid-cols-2 xl:grid-cols-3">
        {Array.from({ length: 6 }, (_, index) => (
            <div key={index} className="animate-pulse" aria-hidden="true">
                <div className="aspect-[4/5] rounded-lg bg-gray-200" />
                <div className="mt-3 h-4 w-3/4 rounded bg-gray-200" />
                <div className="mt-2 h-3 w-1/2 rounded bg-gray-100" />
                <div className="mt-3 h-4 w-1/4 rounded bg-gray-200" />
            </div>
        ))}
        <span className="sr-only">Loading products</span>
    </div>
);

export default ProductSkeleton;
