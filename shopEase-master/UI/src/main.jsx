import React from 'react';
import ReactDOM from 'react-dom/client';

import './index.css';
import 'react-multi-carousel/lib/styles.css';

import { RouterProvider } from 'react-router-dom';
import { Provider } from 'react-redux';

import { router } from './routes';
import store from './store/store';
import AuthBootstrap from './components/AuthBootstrap';
import ErrorBoundary from './components/ErrorBoundary';

const root = ReactDOM.createRoot(
  document.getElementById('root')
);

root.render(
  <Provider store={store}>
    <AuthBootstrap>
      <ErrorBoundary>
        <RouterProvider router={router} />
      </ErrorBoundary>
    </AuthBootstrap>
  </Provider>
);
