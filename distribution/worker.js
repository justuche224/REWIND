// Serves F-Droid repo files without Cloudflare's redirect from "=" to "%3D" in asset paths.
// fdroidserver names icons like icon_<base64>=.png, and F-Droid clients don't follow that redirect.
export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    url.pathname = url.pathname.replaceAll("=", "%3D");
    return env.ASSETS.fetch(new Request(url, request));
  },
};
