import { Link } from 'react-router-dom';
import { formatINR } from '../../utils/format';

const ProductCard = ({ id, title, description, price, brand, thumbnail, slug }) => (
    <article className="group min-w-0">
        <Link to={`/product/${encodeURIComponent(slug ?? id)}`} className="block overflow-hidden rounded-lg border bg-gray-50">
            {thumbnail ? (
                <img className="aspect-[4/5] w-full object-cover transition-transform duration-200 group-hover:scale-[1.02]" src={thumbnail} alt={title ?? 'Product'} loading="lazy" />
            ) : (
                <div className="flex aspect-[4/5] items-center justify-center text-sm text-gray-500">Image unavailable</div>
            )}
        </Link>
        <div className="flex items-start justify-between gap-3 pt-3">
            <div className="min-w-0">
                <Link to={`/product/${encodeURIComponent(slug ?? id)}`} className="font-medium hover:underline">{title}</Link>
                {brand && <p className="mt-1 text-sm text-gray-600">{brand}</p>}
                {description && <p className="mt-1 line-clamp-2 text-sm text-gray-500">{description}</p>}
            </div>
            <p className="shrink-0 font-semibold">{formatINR(price)}</p>
        </div>
    </article>
);

export default ProductCard;
