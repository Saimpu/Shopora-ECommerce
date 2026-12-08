import { Component } from 'react';
class ErrorBoundary extends Component {
    constructor(props) {
        super(props);
        this.state = { hasError: false };
    }

    static getDerivedStateFromError() {
        return { hasError: true };
    }

    render() {
        if (this.state.hasError) {
            return (
                <main className="mx-auto flex min-h-[60vh] max-w-xl flex-col items-center justify-center px-5 text-center">
                    <h1 className="text-2xl font-bold">We hit a problem</h1>
                    <p className="mt-3 text-gray-600">Refresh the page or return to the ShopEase home page.</p>
                    <a href="/" onClick={() => this.setState({ hasError: false })} className="mt-6 rounded-full bg-black px-6 py-3 text-white">Return to ShopEase</a>
                </main>
            );
        }
        return this.props.children;
    }
}

export default ErrorBoundary;
