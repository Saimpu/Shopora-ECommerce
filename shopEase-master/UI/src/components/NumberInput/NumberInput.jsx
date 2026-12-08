import { useEffect, useState } from 'react';

export const NumberInput = ({ quantity, max = 1, min = 1, label = 'Quantity', onChangeQuantity }) => {
    const [value, setValue] = useState(Number(quantity ?? min));
    const [message, setMessage] = useState('');

    useEffect(() => setValue(Number(quantity ?? min)), [min, quantity]);

    const change = nextValue => {
        if (nextValue < min) {
            setMessage(`At least ${min} item is required.`);
            return;
        }
        if (nextValue > max) {
            setMessage('The selected quantity is above available stock.');
            return;
        }
        setMessage('');
        setValue(nextValue);
        onChangeQuantity?.(nextValue);
    };

    return (
        <div>
            <div className="flex items-center">
                <button type="button" aria-label={`Decrease ${label.toLowerCase()}`} disabled={value <= min} onClick={() => change(value - 1)}
                    className="h-11 w-10 rounded-l-lg border border-gray-300 bg-gray-100 text-lg hover:bg-gray-200 disabled:opacity-40">−</button>
                <output aria-label={label} className="flex h-11 w-12 items-center justify-center border-y border-gray-300 bg-white text-sm">{value}</output>
                <button type="button" aria-label={`Increase ${label.toLowerCase()}`} disabled={value >= max} onClick={() => change(value + 1)}
                    className="h-11 w-10 rounded-r-lg border border-gray-300 bg-gray-100 text-lg hover:bg-gray-200 disabled:opacity-40">+</button>
            </div>
            {message && <p role="status" className="mt-1 max-w-36 text-center text-xs text-red-700">{message}</p>}
        </div>
    );
};
