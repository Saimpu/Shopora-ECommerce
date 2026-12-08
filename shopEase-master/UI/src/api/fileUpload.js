import api from './client';


export const fileUploadAPI = async (data, onUploadProgress) => {
    const response = await api.post('/api/file', data, {
        onUploadProgress: progress => {
            if (typeof onUploadProgress === 'function' && progress.total) {
                onUploadProgress(Math.round((progress.loaded * 100) / progress.total));
            }
        }
    });
    return response.data;
}
