import React, { useEffect, useState } from 'react';

const SizeFilter = ({ sizes = [], hidleTitle, multi = true, onChange, selectedSize }) => {
  const [appliedSize, setAppliedSize] = useState(selectedSize ? [selectedSize] : []);

  useEffect(() => {
    setAppliedSize(selectedSize ? [selectedSize] : []);
  }, [selectedSize]);

  const toggleSize = item => {
    const next = appliedSize.includes(item)
      ? appliedSize.filter(size => size !== item)
      : multi ? [...appliedSize, item] : [item];
    setAppliedSize(next);
    onChange?.(next);
  };

  return (
    <div className={`flex flex-col ${hidleTitle ? '' : 'mb-4'}`}>
      {!hidleTitle && <p className="mb-4 mt-5 text-base text-black">Size</p>}
      <div className="flex flex-wrap gap-2" role="group" aria-label="Available sizes">
        {sizes.map(item => (
          <button
            key={item}
            type="button"
            aria-pressed={appliedSize.includes(item)}
            onClick={() => toggleSize(item)}
            className={`min-h-11 min-w-12 rounded-lg border px-3 text-sm transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-black focus-visible:ring-offset-2 ${appliedSize.includes(item) ? 'border-black bg-black text-white' : 'border-gray-400 bg-white text-gray-700 hover:border-black'}`}
          >
            {item}
          </button>
        ))}
      </div>
    </div>
  )
}

export default SizeFilter
