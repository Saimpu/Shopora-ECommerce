import { colorSelector } from '../../components/Filters/ColorsFilter';

const ProductColors = ({ colors = [], selectedColor, onChange }) => {
  return (
    <div className="flex flex-wrap gap-2 pt-2">
        {colors.map(color => (
            <button key={color} type="button" onClick={() => onChange?.(color)} aria-label={`Select ${color} color`}
                aria-pressed={selectedColor === color} title={color}
                className={`h-8 w-8 rounded-full border-2 ${selectedColor === color ? 'border-black ring-2 ring-gray-300' : 'border-gray-300'}`}
                style={{ backgroundColor: colorSelector[color] ?? color }} />
        ))}
    </div>
  )
}

export default ProductColors
