import {
    addToCart,
    deleteCart,
    removeFromCart,
    updateQuantity
} from "../features/cart";

// Add product to cart
export const addItemToCartAction = (productItem) => {
    return (dispatch, getState) => {
        dispatch(addToCart(productItem));
        updateLocalStorage(getState);
    };
};

// Update product quantity
export const updateItemToCartAction = (productItem) => {
    return (dispatch, getState) => {
        dispatch(updateQuantity({
            variant_id: productItem?.variant_id,
            quantity: productItem?.quantity
        }));

        updateLocalStorage(getState);
    };
};

// Remove product from cart
export const delteItemFromCartAction = (payload) => {
    return (dispatch, getState) => {
        dispatch(removeFromCart(payload));
        updateLocalStorage(getState);
    };
};

// Correctly spelled alias for future use
export const deleteItemFromCartAction =
    delteItemFromCartAction;

// Synchronize cart with local storage
const updateLocalStorage = (getState) => {
    const cart = getState()?.cartState?.cart ?? [];

    localStorage.setItem(
        'cart',
        JSON.stringify(cart)
    );
};

// Clear cart after successful order
export const clearCart = () => {
    return (dispatch) => {
        dispatch(deleteCart());
        localStorage.removeItem('cart');
        localStorage.removeItem('cartOwnerId');
    };
};

// Associate a persisted cart with the authenticated customer while retaining guest carts on first sign-in.
export const syncCartOwner = (userId) => (dispatch) => {
    if (!userId) return;
    const ownerId = localStorage.getItem('cartOwnerId');
    if (ownerId && ownerId !== String(userId)) dispatch(clearCart());
    localStorage.setItem('cartOwnerId', String(userId));
};
