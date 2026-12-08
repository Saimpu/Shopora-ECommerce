import { Link } from 'react-router-dom';
import HeroImg from '../../assets/img/hero-img.png';
import HeroMobile from '../../assets/img/hero-mobile.webp';
import './HeroSection.css';

const HeroSection = () => (
    <section className="hero-section relative isolate flex min-h-[460px] items-center overflow-hidden bg-cover bg-center sm:min-h-[540px] lg:min-h-[650px]"
        aria-labelledby="hero-heading">
        <picture className="hero-background absolute inset-0 -z-20 block h-full w-full" aria-hidden="true">
            <source srcSet={HeroMobile} media="(max-width: 767px)" type="image/webp" />
            <img src={HeroImg} alt="" className="h-full w-full object-cover object-center" fetchPriority="high" decoding="async" />
        </picture>
        <div className="hero-overlay absolute inset-0 -z-10 bg-gradient-to-r from-black/70 via-black/35 to-black/5" />
        <div className="hero-content mx-auto w-full max-w-7xl px-5 py-14 sm:px-8 lg:px-16">
            <div className="hero-copy">
                <p className="hero-eyebrow text-xs font-semibold uppercase tracking-[0.22em] text-white/80 sm:text-sm">Everyday essentials, considered</p>
                <h1 id="hero-heading" className="hero-heading mt-4 max-w-2xl text-4xl font-bold leading-tight text-white sm:text-5xl lg:text-6xl">
                    Find your next favorite.
                </h1>
                <p className="hero-description mt-4 max-w-lg text-base leading-7 text-white/90 sm:text-lg">
                    Explore quality pieces for every day, with new arrivals chosen for comfort and lasting style.
                </p>
                <Link to="/products" className="hero-action mt-7 inline-flex min-h-12 items-center justify-center rounded-full bg-white px-7 font-semibold text-gray-950 transition hover:bg-gray-100 focus:outline-none focus:ring-2 focus:ring-white focus:ring-offset-2 focus:ring-offset-gray-900">
                    Shop the collection
                </Link>
            </div>
        </div>
    </section>
);

export default HeroSection;
