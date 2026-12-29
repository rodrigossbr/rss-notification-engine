// coverage:ignore-file
import 'package:web/web.dart' as web;

void syncUrlLangQuery(String langCode) {
  final current = Uri.tryParse(web.window.location.href);
  if (current == null || !current.queryParameters.containsKey('lang')) {
    return;
  }
  final updated = current.replace(
    queryParameters: {...current.queryParameters, 'lang': langCode},
  );
  web.window.history.replaceState(null, '', updated.toString());
}
