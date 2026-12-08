import { useState } from 'react';
import GoogleSignIn from '../../components/Buttons/GoogleSignIn';
import { Link } from 'react-router-dom';
import { registerAPI } from '../../api/authentication';
import { formatApiError } from '../../utils/format';
import VerifyCode from './VerifyCode';

const initialValues = { firstName: '', lastName: '', email: '', password: '', confirmPassword: '' };

const Register = () => {
    const [values, setValues] = useState(initialValues);
    const [error, setError] = useState('');
    const [isSubmitting, setIsSubmitting] = useState(false);
    const [verificationEmail, setVerificationEmail] = useState('');

    const onChange = event => setValues(previous => ({ ...previous, [event.target.name]: event.target.value }));

    const onSubmit = async event => {
        event.preventDefault();
        setError('');
        if (values.password !== values.confirmPassword) {
            setError('The passwords do not match.');
            return;
        }

        setIsSubmitting(true);
        try {
            const email = values.email.trim();
            const response = await registerAPI({
                firstName: values.firstName.trim(),
                lastName: values.lastName.trim(),
                email,
                password: values.password,
            });
            if (response?.code !== 200) throw new Error(response?.message || 'Unable to create the account.');
            setVerificationEmail(email);
        } catch (requestError) {
            setError(formatApiError(requestError, 'Unable to create the account. Check your details and try again.'));
        } finally {
            setIsSubmitting(false);
        }
    };

    if (verificationEmail) return <VerifyCode email={verificationEmail} />;

    return (
        <div className="w-full px-8 py-6 lg:w-[70%]">
            <h1 className="pb-4 text-3xl font-bold">Create your account</h1>
            <GoogleSignIn />
            <p className="w-full py-2 text-center text-gray-500">OR</p>
            <form onSubmit={onSubmit} autoComplete="on" className="space-y-3 pt-3">
                <div className="grid gap-3 sm:grid-cols-2">
                    <label className="block">First name
                        <input name="firstName" value={values.firstName} onChange={onChange} required maxLength={100} autoComplete="given-name" className="mt-1 h-12 w-full rounded border border-gray-400 px-3" />
                    </label>
                    <label className="block">Last name
                        <input name="lastName" value={values.lastName} onChange={onChange} required maxLength={100} autoComplete="family-name" className="mt-1 h-12 w-full rounded border border-gray-400 px-3" />
                    </label>
                </div>
                <label className="block">Email address
                    <input type="email" name="email" value={values.email} onChange={onChange} required maxLength={254} autoComplete="email" className="mt-1 h-12 w-full rounded border border-gray-400 px-3" />
                </label>
                <label className="block">Password
                    <input type="password" name="password" value={values.password} onChange={onChange} required autoComplete="new-password" className="mt-1 h-12 w-full rounded border border-gray-400 px-3" />
                </label>
                <label className="block">Confirm password
                    <input type="password" name="confirmPassword" value={values.confirmPassword} onChange={onChange} required autoComplete="new-password" className="mt-1 h-12 w-full rounded border border-gray-400 px-3" />
                </label>
                {error && <p role="alert" className="text-sm text-red-700">{error}</p>}
                <button type="submit" disabled={isSubmitting} className="h-12 w-full rounded-lg bg-black text-white hover:opacity-80 disabled:opacity-50">
                    {isSubmitting ? 'Creating account…' : 'Create account'}
                </button>
            </form>
            <Link to="/v1/login" className="mt-4 inline-block underline text-gray-600">Already have an account? Sign in</Link>
        </div>
    );
};

export default Register;
