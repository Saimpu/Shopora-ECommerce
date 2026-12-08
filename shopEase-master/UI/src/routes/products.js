import { getProductBySlug } from '../api/fetchProducts';
import { setLoading } from '../store/features/common';
import store from '../store/store';

export const loadProductBySlug = async ({params}) =>{
    try{
        store.dispatch(setLoading(true));
        const product = await getProductBySlug(params?.slug);
        if (!product) throw new Response('Product not found', { status: 404 });
        return {product};
    }
    catch(error){
        throw error;
    } finally {
        store.dispatch(setLoading(false));
    }
}
