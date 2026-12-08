import { useEffect, useState } from 'react';
import { Admin, AppBar, Layout, Resource, TitlePortal, fetchUtils } from 'react-admin';
import { Link } from 'react-router-dom';
import ProductList from './ProductList';
import EditProduct from './EditProduct';
import CreateProduct from './CreateProduct';
import CategoryList from './Category/CategoryList';
import CategoryEdit from './Category/CategoryEdit';
import CategoryCreate from './Category/CategoryCreate';
import OrderManagement from './OrderManagement';
import { API_BASE_URL } from '../../api/constant';
import { fileUploadAPI } from '../../api/fileUpload';
import { logOut } from '../../utils/jwt-helper';

const apiRoot = API_BASE_URL + '/api';

const httpClient = (url, options = {}) => {
    const headers = new Headers(options.headers ?? {});
    const token = localStorage.getItem('authToken');
    if (token) headers.set('Authorization', 'Bearer ' + token);
    if (options.body && !(options.body instanceof FormData) && !headers.has('Content-Type')) {
        headers.set('Content-Type', 'application/json');
    }
    return fetchUtils.fetchJson(url, { ...options, headers }).catch(error => {
        if (error?.status === 401 && localStorage.getItem('authToken')) {
            logOut();
            window.dispatchEvent(new Event('shopease:auth-expired'));
        }
        throw error;
    });
};

const requestJson = async (url, options) => {
    const response = await httpClient(url, options);
    return response.json;
};

const asList = payload => Array.isArray(payload) ? payload : [];

const dataProvider = {
    getList: async (resource, params) => {
        const items = asList(await requestJson(apiRoot + '/' + resource));
        const filtered = items.filter(item => Object.entries(params.filter ?? {}).every(([key, value]) =>
            key === 'q' ? JSON.stringify(item).toLowerCase().includes(String(value).toLowerCase()) : String(item?.[key] ?? '') === String(value)
        ));
        const sortField = params.sort?.field;
        const sorted = sortField ? [...filtered].sort((left, right) => {
            const a = left?.[sortField];
            const b = right?.[sortField];
            const comparison = typeof a === 'number' && typeof b === 'number' ? a - b : String(a ?? '').localeCompare(String(b ?? ''));
            return params.sort.order === 'DESC' ? -comparison : comparison;
        }) : filtered;
        const { page = 1, perPage = sorted.length || 1 } = params.pagination ?? {};
        const start = (page - 1) * perPage;
        return { data: sorted.slice(start, start + perPage), total: sorted.length };
    },
    getOne: async (resource, params) => ({ data: await requestJson(apiRoot + '/' + resource + '/' + encodeURIComponent(params.id)) }),
    getMany: async (resource, params) => {
        const requested = new Set((params.ids ?? []).map(String));
        const items = asList(await requestJson(apiRoot + '/' + resource));
        return { data: items.filter(item => requested.has(String(item.id))) };
    },
    getManyReference: async (resource, params) => {
        const items = asList(await requestJson(apiRoot + '/' + resource));
        const filtered = items.filter(item => String(item?.[params.target] ?? '') === String(params.id));
        return { data: filtered, total: filtered.length };
    },
    create: async (resource, params) => {
        const data = resource === 'products' ? await prepareProductData(params.data) : params.data;
        return { data: await requestJson(apiRoot + '/' + resource, { method: 'POST', body: JSON.stringify(data) }) };
    },
    update: async (resource, params) => {
        const data = resource === 'products' ? await prepareProductData(params.data) : params.data;
        return { data: await requestJson(apiRoot + '/' + resource + '/' + encodeURIComponent(params.id), { method: 'PUT', body: JSON.stringify(data) }) };
    },
    delete: async (resource, params) => {
        if (resource !== 'category') throw new Error('The backend does not provide product deletion.');
        await requestJson(apiRoot + '/' + resource + '/' + encodeURIComponent(params.id), { method: 'DELETE' });
        return { data: params.previousData ?? { id: params.id } };
    },
    deleteMany: async (resource, params) => {
        if (resource !== 'category') throw new Error('The backend does not provide product deletion.');
        await Promise.all((params.ids ?? []).map(id => requestJson(apiRoot + '/' + resource + '/' + encodeURIComponent(id), { method: 'DELETE' })));
        return { data: params.ids ?? [] };
    }
};

const safeFileName = name => {
    const normalized = String(name ?? 'image').normalize('NFKD').replace(/[^a-zA-Z0-9._-]+/g, '-').replace(/^-+|-+$/g, '');
    return Date.now() + '-' + Math.random().toString(36).slice(2, 7) + '-' + normalized;
};

const uploadImage = async value => {
    const rawFile = value?.rawFile;
    if (!rawFile) return typeof value === 'string' ? value : value?.src ?? '';
    if (!rawFile.type?.startsWith('image/')) throw new Error('Choose a supported image file.');
    if (rawFile.size > 5 * 1024 * 1024) throw new Error('Choose an image smaller than 5 MB.');
    const fileName = safeFileName(rawFile.name);
    const formData = new FormData();
    formData.append('file', rawFile);
    formData.append('fileName', fileName);
    let result;
    try {
        result = await fileUploadAPI(formData, progress => {
            window.dispatchEvent(new CustomEvent('shopease:upload-progress', { detail: { fileName: rawFile.name, progress } }));
        });
    } finally {
        window.dispatchEvent(new Event('shopease:upload-complete'));
    }
    if (!result?.imageUrl) throw new Error('The upload endpoint did not return an image URL.');
    return result.imageUrl;
};

const prepareProductData = async formData => {
    const { thumbnail, productResources = [], ...rest } = formData;
    const thumbnailUrl = await uploadImage(thumbnail);
    const resources = [];
    for (const resource of productResources) {
        const url = await uploadImage(resource?.url);
        if (!url) throw new Error('Choose an image for every product resource.');
        resources.push({ ...resource, url });
    }
    if (thumbnailUrl && !resources.some(resource => resource.url === thumbnailUrl)) {
        resources.unshift({ name: 'Primary image', url: thumbnailUrl, type: 'image', isPrimary: true });
        for (let index = 1; index < resources.length; index += 1) resources[index].isPrimary = false;
    } else if (thumbnailUrl) {
        resources.forEach(resource => { resource.isPrimary = resource.url === thumbnailUrl; });
    }
    return { ...rest, productResources: resources };
};

const AdminAppBar = props => (
    <AppBar {...props}>
        <TitlePortal />
        <Link to="/" className="ml-auto rounded-full border border-white/50 px-4 py-2 text-sm text-white hover:bg-white/10">Return to storefront</Link>
    </AppBar>
);

const AdminLayout = props => <Layout {...props} appBar={AdminAppBar} />;

const UploadProgress = () => {
    const [upload, setUpload] = useState(null);
    useEffect(() => {
        const handleProgress = event => setUpload(event.detail);
        const handleComplete = () => setUpload(null);
        window.addEventListener('shopease:upload-progress', handleProgress);
        window.addEventListener('shopease:upload-complete', handleComplete);
        return () => {
            window.removeEventListener('shopease:upload-progress', handleProgress);
            window.removeEventListener('shopease:upload-complete', handleComplete);
        };
    }, []);
    if (!upload) return null;
    return <div className="fixed bottom-4 right-4 z-50 w-72 rounded-lg bg-white p-4 shadow-lg" role="status">
        <p className="truncate text-sm font-medium">Uploading {upload.fileName}</p>
        <div className="mt-2 h-2 overflow-hidden rounded bg-gray-200"><div className="h-full bg-black transition-all" style={{ width: upload.progress + '%' }} /></div>
        <p className="mt-1 text-right text-xs text-gray-500">{upload.progress}%</p>
    </div>;
};

export const AdminPanel = () => (
    <div className="min-h-screen">
        <UploadProgress />
        <Admin dataProvider={dataProvider} basename="/admin" title="ShopEase Admin" layout={AdminLayout}>
            <Resource name="products" list={ProductList} edit={EditProduct} create={CreateProduct} />
            <Resource name="category" list={CategoryList} edit={CategoryEdit} create={CategoryCreate} />
            <Resource name="orders" list={OrderManagement} options={{ label: 'Orders' }} />
        </Admin>
    </div>
);
