const Footer = ({ content }) => (
    <footer className="mt-10 bg-gray-950 py-10 text-white">
        <div className="mx-auto grid max-w-7xl grid-cols-2 gap-8 px-5 sm:px-8 md:grid-cols-3 lg:grid-cols-4 lg:px-10">
            {(content?.items ?? []).map((item, index) => (
                <section key={item.title ?? index}>
                    <h2 className="text-sm font-semibold uppercase tracking-wider">{item.title}</h2>
                    {item.description && <p className="mt-3 max-w-xs text-sm leading-6 text-gray-300">{item.description}</p>}
                    <ul className="mt-3 space-y-2">
                        {(item.list ?? []).map((link, linkIndex) => (
                            <li key={link.path + linkIndex}>
                                <a href={link.path} className="text-sm text-gray-300 transition hover:text-white hover:underline focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-white">{link.label}</a>
                            </li>
                        ))}
                    </ul>
                </section>
            ))}
        </div>
        <p className="mx-auto mt-9 max-w-7xl border-t border-white/15 px-5 pt-5 text-center text-xs text-gray-400 sm:px-8 lg:px-10">{content?.copyright}</p>
    </footer>
);

export default Footer;
