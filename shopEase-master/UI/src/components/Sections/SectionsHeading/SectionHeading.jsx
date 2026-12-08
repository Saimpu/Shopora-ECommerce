const SectionHeading = ({ title, id }) => (
    <div className="my-5 flex items-center gap-3 px-4 sm:px-8">
        <div aria-hidden="true" className="h-9 w-1.5 rounded-full bg-gray-950" />
        <h2 id={id} className="text-xl font-semibold sm:text-2xl">{title}</h2>
    </div>
);

export default SectionHeading
