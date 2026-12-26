import 'url_launcher_stub.dart'
    if (dart.library.js_interop) 'url_launcher_web.dart'
    as impl;

void openExternalUrl(String url) {
  impl.openExternalUrlImpl(url);
}
