import { createSlice } from "@reduxjs/toolkit";

export const initialState = {
    userInfo: {},
    orders: [],
    authReady: false,
};

export const userSlice = createSlice({
    name: "userSlice",
    initialState,

    reducers: {

        // Load user profile information
        loadUserInfo: (state, action) => {
            state.userInfo = action.payload ?? {};
            state.authReady = true;
        },

        setAuthReady: (state, action) => {
            state.authReady = Boolean(action.payload);
        },

        clearUserInfo: (state) => {
            state.userInfo = {};
            state.orders = [];
            state.authReady = true;
        },

        // Save a new address
        saveAddress: (state, action) => {
            const addresses = [
                ...(state.userInfo?.addressList ?? [])
            ];

            addresses.push(action.payload);

            state.userInfo = {
                ...state.userInfo,
                addressList: addresses
            };
        },

        upsertAddress: (state, action) => {
            const addresses = [...(state.userInfo?.addressList ?? [])];
            const index = addresses.findIndex(address => address.id === action.payload?.id);
            if (index < 0) addresses.push(action.payload);
            else addresses[index] = action.payload;
            state.userInfo = { ...state.userInfo, addressList: addresses };
        },

        // Remove an existing address
        removeAddress: (state, action) => {
            state.userInfo = {
                ...state.userInfo,
                addressList: (
                    state.userInfo?.addressList ?? []
                ).filter(
                    address => address.id !== action.payload
                )
            };
        },

        // Load customer orders
        loadOrders: (state, action) => {
            state.orders = action.payload ?? [];
        },

        // Update cancelled order status
        cancelOrder: (state, action) => {
            state.orders = (state.orders ?? []).map(order => {
                if (order.id === action.payload) {
                    return {
                        ...order,
                        orderStatus: "CANCELLED"
                    };
                }

                return order;
            });
        }
    }
});

// Export actions
export const {
    loadUserInfo,
    setAuthReady,
    clearUserInfo,
    saveAddress,
    upsertAddress,
    removeAddress,
    loadOrders,
    cancelOrder
} = userSlice.actions;

// Select user information
export const selectUserInfo = (state) =>
    state?.userState?.userInfo ?? {};

export const selectAuthReady = state => Boolean(state?.userState?.authReady);

// Select customer orders
export const selectAllOrders = (state) =>
    state?.userState?.orders ?? [];

// Check whether the user is an administrator
export const selectIsUserAdmin = (state) => {
    const authorities =
        state?.userState?.userInfo?.authorityList ?? [];

    return authorities.some(authority =>
        authority === "ADMIN" ||
        authority?.authority === "ADMIN" ||
        authority?.roleCode === "ADMIN"
    );
};

// Export reducer
export default userSlice.reducer;
