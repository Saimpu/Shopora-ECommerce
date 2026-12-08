import { useEffect, useState } from 'react';
import { useDispatch, useSelector } from 'react-redux';
import { deleteAddressAPI, updateUserProfileAPI } from '../../api/userInfo';
import { setLoading } from '../../store/features/common';
import { loadUserInfo, removeAddress, selectUserInfo } from '../../store/features/user';
import { formatApiError } from '../../utils/format';
import AddAddress from './AddAddress';

const Profile = () => {
    const userInfo = useSelector(selectUserInfo);
    const dispatch = useDispatch();
    const [showAddressForm, setShowAddressForm] = useState(false);
    const [editingAddress, setEditingAddress] = useState(null);
    const [editingProfile, setEditingProfile] = useState(false);
    const [profile, setProfile] = useState({ firstName: '', lastName: '', phoneNumber: '' });
    const [error, setError] = useState('');
    const [notice, setNotice] = useState('');

    useEffect(() => {
        setProfile({
            firstName: userInfo?.firstName ?? '',
            lastName: userInfo?.lastName ?? '',
            phoneNumber: userInfo?.phoneNumber ?? ''
        });
    }, [userInfo?.firstName, userInfo?.lastName, userInfo?.phoneNumber]);

    const saveProfile = async event => {
        event.preventDefault();
        setError('');
        setNotice('');
        dispatch(setLoading(true));
        try {
            const updated = await updateUserProfileAPI(profile);
            dispatch(loadUserInfo(updated));
            setEditingProfile(false);
            setNotice('Contact details updated.');
        } catch (requestError) {
            setError(formatApiError(requestError, 'Contact details could not be updated.'));
        } finally {
            dispatch(setLoading(false));
        }
    };

    const deleteAddress = async address => {
        if (!window.confirm(`Remove the address for ${address.name}?`)) return;
        setError('');
        try {
            await deleteAddressAPI(address.id);
            dispatch(removeAddress(address.id));
            setNotice('Address removed.');
        } catch (requestError) {
            setError(formatApiError(requestError, 'Address could not be removed.'));
        }
    };

    const closeAddressForm = () => {
        setShowAddressForm(false);
        setEditingAddress(null);
    };

    return (
        <section>
            <h1 className="text-2xl font-semibold">My profile</h1>
            {notice && <p role="status" className="mt-3 rounded bg-green-50 p-3 text-green-800">{notice}</p>}
            {error && <p role="alert" className="mt-3 rounded bg-red-50 p-3 text-red-700">{error}</p>}

            {!showAddressForm && !editingAddress && (
                <>
                    <div className="mt-5 border-b pb-5">
                        <div className="flex items-center justify-between gap-3">
                            <h2 className="text-xl font-semibold">Contact details</h2>
                            <button type="button" className="underline" onClick={() => { setEditingProfile(value => !value); setError(''); }}>
                                {editingProfile ? 'Cancel edit' : 'Edit'}
                            </button>
                        </div>
                        {editingProfile ? (
                            <form onSubmit={saveProfile} className="mt-4 max-w-lg space-y-3">
                                <label className="block">First name
                                    <input value={profile.firstName} onChange={event => setProfile({ ...profile, firstName: event.target.value })} required maxLength={100} className="mt-1 h-11 w-full rounded border p-2" />
                                </label>
                                <label className="block">Last name
                                    <input value={profile.lastName} onChange={event => setProfile({ ...profile, lastName: event.target.value })} required maxLength={100} className="mt-1 h-11 w-full rounded border p-2" />
                                </label>
                                <label className="block">Mobile number
                                    <input value={profile.phoneNumber} onChange={event => setProfile({ ...profile, phoneNumber: event.target.value })} required inputMode="numeric" pattern="[6-9][0-9]{9}" maxLength={10} className="mt-1 h-11 w-full rounded border p-2" />
                                </label>
                                <button type="submit" className="rounded bg-black px-5 py-3 text-white">Save contact details</button>
                            </form>
                        ) : (
                            <dl className="mt-3 grid gap-3 sm:grid-cols-2">
                                <div><dt className="font-semibold text-gray-600">Name</dt><dd>{userInfo?.firstName} {userInfo?.lastName}</dd></div>
                                <div><dt className="font-semibold text-gray-600">Phone number</dt><dd>{userInfo?.phoneNumber || 'Not added'}</dd></div>
                                <div><dt className="font-semibold text-gray-600">Email</dt><dd>{userInfo?.email}</dd></div>
                            </dl>
                        )}
                    </div>

                    <div className="pt-5">
                        <div className="flex items-center justify-between gap-3">
                            <h2 className="text-xl font-semibold">Saved addresses</h2>
                            <button type="button" className="underline" onClick={() => { setShowAddressForm(true); setError(''); }}>Add address</button>
                        </div>
                        {userInfo?.addressList?.length ? (
                            <div className="mt-4 grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
                                {userInfo.addressList.map(address => (
                                    <article key={address.id} className="rounded-lg border bg-gray-50 p-4">
                                        <p className="font-semibold">{address.name}</p>
                                        <p>{address.phoneNumber}</p>
                                        <p className="mt-2">{address.street}</p>
                                        <p>{address.city}, {address.state} {address.zipCode}</p>
                                        <div className="mt-4 flex gap-4">
                                            <button type="button" className="underline" onClick={() => setEditingAddress(address)}>Edit</button>
                                            <button type="button" className="underline" onClick={() => deleteAddress(address)}>Remove</button>
                                        </div>
                                    </article>
                                ))}
                            </div>
                        ) : <p className="mt-3 text-gray-600">No saved addresses yet.</p>}
                    </div>
                </>
            )}

            {showAddressForm && <AddAddress onCancel={closeAddressForm} onSaved={() => { closeAddressForm(); setNotice('Address saved.'); }} />}
            {editingAddress && <AddAddress address={editingAddress} onCancel={closeAddressForm} onSaved={() => { closeAddressForm(); setNotice('Address updated.'); }} />}
        </section>
    );
};

export default Profile;
