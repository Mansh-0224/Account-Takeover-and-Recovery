/* Set this to the public API origin when frontend and backend use different hosts. */
(function () {
    const localHost = window.location.hostname === "localhost" || window.location.hostname === "127.0.0.1";
    window.ATO_API_BASE_URL = window.ATO_API_BASE_URL ||
        (localHost ? "http://localhost:8080" : window.location.origin);
})();
