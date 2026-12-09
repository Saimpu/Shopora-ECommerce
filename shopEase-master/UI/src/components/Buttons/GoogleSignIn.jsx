import React, { useCallback } from 'react';
import GoogleLogo from '../../assets/img/Google.png';
import { API_BASE_URL } from '../../api/constant';

const GoogleSignIn = () => {

  const handleClick = useCallback(() => {

    const oauthBaseUrl = import.meta.env.PROD
      ? window.location.origin
      : API_BASE_URL;

    const authorizationUrl = new URL(
      '/oauth2/authorization/google',
      oauthBaseUrl
    );

    window.location.assign(authorizationUrl.toString());

  }, []);

  return (
    <button
      type="button"
      onClick={handleClick}
      className="flex min-h-12 w-full items-center justify-center rounded border border-gray-300 bg-white transition-colors hover:bg-slate-50 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-black focus-visible:ring-offset-2"
    >
      <img
        src={GoogleLogo}
        alt=""
        aria-hidden="true"
        className="h-5 w-5"
      />

      <span className="px-2 text-gray-700">
        Continue with Google
      </span>
    </button>
  );
};

export default GoogleSignIn;