import { useState } from 'react';
import { useDispatch } from 'react-redux';
import { addAddressAPI, updateAddressAPI } from '../../api/userInfo';
import { setLoading } from '../../store/features/common';
import { upsertAddress } from '../../store/features/user';
import { formatApiError } from '../../utils/format';

const emptyAddress = { name: '', phoneNumber: '', street: '', city: '', state: '', zipCode: '' };

const AddAddress = ({ address, onCancel, onSaved }) => {
    const [values, setValues] = useState({ ...emptyAddress, ...address });
    const [error, setError] = useState('');
    const [isSaving, setIsSaving] = useState(false);
    const dispatch = useDispatch();
    const isEditing = Boolean(address?.id);

    const onSubmit = async event => {
        event.preventDefault();
        setError('');
        setIsSaving(true);
        dispatch(setLoading(true));
        try {
            const savedAddress = isEditing
                ? await updateAddressAPI(address.id, values)
                : await addAddressAPI(values);
            dispatch(upsertAddress(savedAddress));
            onSaved?.(savedAddress);
        } catch (requestError) {
            setError(formatApiError(requestError, 'Address could not be saved.'));
        } finally {
            setIsSaving(false);
            dispatch(setLoading(false));
        }
    };

    const onChange = event => setValues(previous => ({ ...previous, [event.target.name]: event.target.value }));

    return (
        <section className="max-w-xl">
            <h2 className="pt-4 text-xl font-semibold">{isEditing ? 'Edit address' : 'Add address'}</h2>
            <form onSubmit={onSubmit} className="mt-3 space-y-3">
                <label className="block">Full name
                    <input name="name" value={values.name} onChange={onChange} required maxLength={100} autoComplete="name" className="my-1 h-11 w-full rounded border border-gray-400 p-2" />
                </label>
                <label className="block">Mobile number
                    <input name="phoneNumber" value={values.phoneNumber} onChange={onChange} required inputMode="numeric" pattern="[6-9][0-9]{9}" maxLength={10} autoComplete="tel" className="my-1 h-11 w-full rounded border border-gray-400 p-2" />
                </label>
                <label className="block">Street address
                    <input name="street" value={values.street} onChange={onChange} required className="my-1 h-11 w-full rounded border border-gray-400 p-2" />
                </label>
                <div className="grid gap-3 sm:grid-cols-2">
                    <label className="block">City
                        <input name="city" value={values.city} onChange={onChange} required className="my-1 h-11 w-full rounded border border-gray-400 p-2" />
                    </label>
                    <label className="block">State
                        <input name="state" value={values.state} onChange={onChange} required className="my-1 h-11 w-full rounded border border-gray-400 p-2" />
                    </label>
                </div>
                <label className="block">PIN code
                    <input name="zipCode" value={values.zipCode} onChange={onChange} required inputMode="numeric" className="my-1 h-11 w-full rounded border border-gray-400 p-2" />
                </label>
                {error && <p role="alert" className="text-sm text-red-700">{error}</p>}
                <div className="flex gap-3 pt-2">
                    <button onClick={onCancel} type="button" className="h-11 rounded border border-gray-400 px-5">Cancel</button>
                    <button type="submit" disabled={isSaving} className="h-11 rounded bg-black px-5 text-white disabled:opacity-50">{isSaving ? 'Saving…' : 'Save address'}</button>
                </div>
            </form>
        </section>
    );
};

export default AddAddress;
