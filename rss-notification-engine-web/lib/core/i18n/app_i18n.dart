import 'package:material_ui/material_ui.dart';

import '../models/enums.dart';

enum AppLang {
  pt('pt'),
  en('en');

  const AppLang(this.code);

  final String code;

  AppLang get opposite => this == AppLang.pt ? AppLang.en : AppLang.pt;
}

AppLang? parseLangParam(String? raw) {
  if (raw == null) return null;
  final normalized = raw.trim().toLowerCase();
  if (normalized == 'pt' || normalized == 'pt-br' || normalized == 'pt_br') {
    return AppLang.pt;
  }
  if (normalized == 'en' || normalized == 'en-us' || normalized == 'en_us') {
    return AppLang.en;
  }
  return null;
}

AppLang resolveInitialAppLang({
  String? urlLang,
  String? savedLang,
  String? localeLanguageCode,
}) {
  final fromUrl = parseLangParam(urlLang);
  if (fromUrl != null) return fromUrl;

  final fromSaved = parseLangParam(savedLang);
  if (fromSaved != null) return fromSaved;

  final locale = (localeLanguageCode ?? '').trim().toLowerCase();
  if (locale.startsWith('pt')) return AppLang.pt;
  if (locale.isNotEmpty) return AppLang.en;
  return AppLang.pt;
}

class AppI18nScope extends InheritedWidget {
  const AppI18nScope({super.key, required this.lang, required super.child});

  final AppLang lang;

  static AppLang maybeOf(BuildContext context) {
    final scope = context.dependOnInheritedWidgetOfExactType<AppI18nScope>();
    return scope?.lang ?? AppLang.pt;
  }

  @override
  bool updateShouldNotify(AppI18nScope oldWidget) => oldWidget.lang != lang;
}

class SettingFieldMeta {
  const SettingFieldMeta({this.hint, required this.helper});

  final String? hint;
  final String helper;
}

class AppStrings {
  const AppStrings._(this.lang);

  final AppLang lang;

  static const pt = AppStrings._(AppLang.pt);
  static const en = AppStrings._(AppLang.en);

  static AppStrings of(BuildContext context) {
    return AppI18nScope.maybeOf(context) == AppLang.en ? en : pt;
  }

  bool get isPt => lang == AppLang.pt;

  String t(String ptText, String enText) => isPt ? ptText : enText;

  // Language switcher
  String get langToggleTooltip =>
      t('Switch to English', 'Mudar para Português');
  String get langToggleSemantics =>
      t('Alternar idioma para Inglês', 'Switch language to Portuguese');

  // Navigation destinations
  String get navHomeLabel => t('Início', 'Home');
  String get navHomeTitle =>
      t('Dashboard & Visão Geral', 'Dashboard & Overview');
  String get navSendLabel => t('Enviar', 'Send');
  String get navSendTitle => t('Enviar Notificações', 'Send Notifications');
  String get navProvidersLabel => t('Provedores', 'Providers');
  String get navProvidersTitle =>
      t('Gestão de Provedores (MongoDB)', 'Provider Management (MongoDB)');
  String get navLogsLabel => t('Histórico', 'History');
  String get navLogsTitle =>
      t('Logs & Replay de Entregas', 'Delivery Logs & Replay');

  // Shell
  String get encryptionNote => t(
    'Segredos criptografados em AES-256-GCM no MongoDB.',
    'Secrets encrypted with AES-256-GCM in MongoDB.',
  );
  String get apiChecking => t('Verificando API...', 'Checking API...');
  String get apiOnline => t('API Online', 'API Online');
  String get apiOffline => t('API Offline', 'API Offline');
  String get themeToLight =>
      t('Alternar para tema claro', 'Switch to light theme');
  String get themeToDark =>
      t('Alternar para tema escuro', 'Switch to dark theme');
  String swaggerTooltipCompact(String url) =>
      t('Abrir Swagger API ($url)', 'Open Swagger API ($url)');
  String swaggerTooltipFull(String url) => t(
    'Abrir documentação interativa ($url)',
    'Open interactive API docs ($url)',
  );
  String get settingsTooltip =>
      t('Configurar conexão da API', 'Configure API connection');
  String get footerCopy => t(
    '© 2026 Rodrigo S. Santos • Licença MIT • RSS Notification Engine',
    '© 2026 Rodrigo S. Santos • MIT License • RSS Notification Engine',
  );

  // Common
  String get retry => t('Tentar novamente', 'Try again');
  String get cancel => t('Cancelar', 'Cancel');
  String get close => t('Fechar', 'Close');
  String get save => t('Salvar', 'Save');
  String get delete => t('Excluir', 'Delete');
  String get edit => t('Editar', 'Edit');
  String get clear => t('Limpar', 'Clear');
  String get filter => t('Filtrar', 'Filter');
  String get all => t('Todos', 'All');
  String get remove => t('Remover', 'Remove');
  String get examplePrefix => t('Ex.:', 'e.g.');

  // Enums
  String channelLabel(NotificationChannel channel) {
    return switch (channel) {
      NotificationChannel.email => t('E-mail', 'Email'),
      NotificationChannel.push => 'Push',
      NotificationChannel.whatsapp => 'WhatsApp',
      NotificationChannel.sms => 'SMS',
    };
  }

  String channelHint(NotificationChannel channel) {
    return switch (channel) {
      NotificationChannel.email => t('usuario@dominio.com', 'user@domain.com'),
      NotificationChannel.push => t('meu-topico-ntfy', 'my-ntfy-topic'),
      NotificationChannel.whatsapp => '+5551999999999',
      NotificationChannel.sms => '+5551999999999',
    };
  }

  String statusLabel(NotificationStatus status) {
    return switch (status) {
      NotificationStatus.pending => t('Pendente', 'Pending'),
      NotificationStatus.queued => t('Na fila', 'Queued'),
      NotificationStatus.processing => t('Processando', 'Processing'),
      NotificationStatus.retrying => t('Retentando', 'Retrying'),
      NotificationStatus.sent => t('Enviada', 'Sent'),
      NotificationStatus.delivered => t('Entregue', 'Delivered'),
      NotificationStatus.read => t('Lida', 'Read'),
      NotificationStatus.bounced => t('Bounce', 'Bounced'),
      NotificationStatus.failed => t('Falhou', 'Failed'),
      NotificationStatus.dlq => 'DLQ',
    };
  }

  // Home page
  String get refreshMetrics => t('Atualizar métricas', 'Refresh metrics');
  String get heroTitle => t(
    'Hub Assíncrono de Notificações Multi-Canal',
    'Asynchronous Multi-Channel Notification Hub',
  );
  String get heroDesc => t(
    'Centralize o disparo de E-mail, Push, WhatsApp e SMS com filas RabbitMQ, retry com backoff exponencial, Dead Letter Queue (DLQ) com replay, provedores gerenciados no MongoDB com criptografia AES-256-GCM e fallback automático por prioridade.',
    'Centralize Email, Push, WhatsApp, and SMS dispatching with RabbitMQ queues, exponential-backoff retries, Dead Letter Queue (DLQ) with replay, MongoDB-managed providers encrypted with AES-256-GCM, and automatic priority fallback.',
  );
  String get sendNotificationBtn =>
      t('Enviar Notificação', 'Send Notification');
  String get manageProvidersBtn =>
      t('Gerenciar Provedores', 'Manage Providers');
  String get kpiTotalLabel => t('Total de Notificações', 'Total Notifications');
  String get kpiTotalSub => t('Registros acumulados', 'Cumulative records');
  String get kpiSentLabel => t('Entregues (24h)', 'Delivered (24h)');
  String get kpiSentSub => t('Status SENT', 'SENT status');
  String get kpiFailedLabel => t('Falhas / DLQ (24h)', 'Failures / DLQ (24h)');
  String get kpiFailedSub => t('Elegíveis para replay', 'Eligible for replay');
  String get kpiProvidersLabel => t('Provedores Ativos', 'Active Providers');
  String get kpiProvidersSub =>
      t('Persistidos no MongoDB', 'Stored in MongoDB');
  String get breakdownByChannel =>
      t('Envios por Canal', 'Deliveries by Channel');
  String get breakdownByStatus =>
      t('Envios por Status', 'Deliveries by Status');
  String get breakdownByProvider =>
      t('Envios por Provedor', 'Deliveries by Provider');
  String get breakdownEmpty =>
      t('Nenhum envio registrado ainda.', 'No deliveries recorded yet.');
  String get supportedChannelsTitle => t(
    'Canais Suportados & Fluxo de Entrega',
    'Supported Channels & Delivery Flow',
  );
  String get viewHistory => t('Ver histórico', 'View history');

  // Send page
  String get sendIntro => t(
    'Adicione 1 ou mais destinatários — envios múltiplos são automaticamente despachados em lote.',
    'Add 1 or more recipients — multiple destinations are automatically dispatched as a batch.',
  );
  String get fillExample => t('Preencher exemplo', 'Fill example');
  String get step1ChannelRouting =>
      t('1. Canal & Roteamento', '1. Channel & Routing');
  String get smsAttachmentsRemoved => t(
    'Anexos removidos: o canal SMS não suporta envio de arquivos.',
    'Attachments removed: the SMS channel does not support file attachments.',
  );
  String get smsDemoNotice => t(
    'Envio real de SMS indisponível nesta demonstração: não existe provedor 100% gratuito contínuo para SMS. O disparo será simulado via Mock e registrado normalmente no histórico.',
    'Real SMS delivery is unavailable in this demo: there is no continuously 100% free SMS provider. Dispatching is simulated via Mock and logged normally in history.',
  );
  String get providerOptionalLabel =>
      t('Provedor (opcional)', 'Provider (optional)');
  String get loadingProviders =>
      t('Carregando provedores...', 'Loading providers...');
  String noActiveProvidersFor(String channelLabel) => t(
    'Nenhum provedor ativo para $channelLabel',
    'No active provider for $channelLabel',
  );
  String get providerAutoHelper => t(
    'Omita para usar prioridade e fallback automático',
    'Leave blank for automatic priority and fallback',
  );
  String get providerAutoOption => t(
    'Automático (prioridade + fallback)',
    'Automatic (priority + fallback)',
  );
  String get maxAttemptsLabel =>
      t('Máx. tentativas (retry)', 'Max attempts (retry)');
  String get maxAttemptsHelper =>
      t('Backoff exponencial + DLQ', 'Exponential backoff + DLQ');
  String attemptsOption(int n) =>
      t('$n tentativa(s)', '$n attempt${n == 1 ? '' : 's'}');
  String get step2RecipientsContent =>
      t('2. Destinatários & Conteúdo', '2. Recipients & Content');
  String get recipientRequiredError =>
      t('Informe ao menos um destinatário', 'Enter at least one recipient');
  String maxRecipientsError(int max) => t(
    'O limite máximo é de $max destinatários',
    'Maximum limit is $max recipients',
  );
  String maxRecipientsReached(int max) => t(
    'Limite máximo de $max destinatários atingido.',
    'Maximum limit of $max recipients reached.',
  );
  String recipientsFieldLabel(String channelLabel) =>
      t('Destinatários ($channelLabel)', 'Recipients ($channelLabel)');
  String recipientsHelper(int max) => t(
    'Digite e pressione Enter, vírgula ou ponto e vírgula para adicionar vários (até $max)',
    'Type and press Enter, comma, or semicolon to add multiple (up to $max)',
  );
  String get addRecipientTooltip =>
      t('Adicionar destinatário', 'Add recipient');
  String get addAnotherHint => t('Adicionar outro...', 'Add another...');
  String get singleRecipientCounter =>
      t('1 destinatário (envio único)', '1 recipient (single send)');
  String batchRecipientsCounter(int count, int max) => t(
    '$count/$max destinatários (envio em lote automático)',
    '$count/$max recipients (automatic batch send)',
  );
  String get idempotencyLabel =>
      t('Idempotency-Key (opcional)', 'Idempotency-Key (optional)');
  String get idempotencyHint =>
      t('Ex.: pedido-1024-confirmacao', 'e.g. order-1024-confirmation');
  String get idempotencyHelper => t(
    'Evita envios duplicados se a mesma requisição for reenviada',
    'Prevents duplicate deliveries if the same request is retried',
  );
  String get subjectLabel => t('Assunto', 'Subject');
  String get pushTitleLabel => t('Título do Push', 'Push Title');
  String get subjectHint =>
      t('Ex.: Atualização da sua conta', 'e.g. Account update');
  String get htmlBodyTitle => t('Corpo em HTML', 'HTML Body');
  String get htmlBodySubtitle => t(
    'Ative para enviar marcação HTML pronta no e-mail',
    'Enable to send pre-rendered HTML markup in the email',
  );
  String get htmlBodyFieldLabel =>
      t('Corpo HTML da mensagem', 'HTML message body');
  String get bodyFieldLabel => t('Corpo da mensagem', 'Message body');
  String get bodyFieldHint => t(
    'Digite o conteúdo pronto para envio...',
    'Enter the ready-to-send content...',
  );
  String get bodyRequiredError =>
      t('O corpo da mensagem é obrigatório', 'Message body is required');
  String get attachmentsHeading =>
      t('Anexos (arquivos)', 'Attachments (files)');
  String get attachFilesBtn => t('Anexar arquivos', 'Attach files');
  String channelNoAttachments(String channelLabel) => t(
    'O canal $channelLabel não suporta envio de arquivos anexos.',
    'The $channelLabel channel does not support file attachments.',
  );
  String providerNoAttachments(String label) => t(
    'O provedor selecionado ($label) não suporta upload direto de arquivos. Selecione um provedor compatível (ex.: SMTP, Resend, Meta WhatsApp, Evolution API ou ntfy).',
    'The selected provider ($label) does not support direct file uploads. Choose a compatible provider (e.g. SMTP, Resend, Meta WhatsApp, Evolution API, or ntfy).',
  );
  String attachmentsHelper(int max) => t(
    'Suportado em E-mail (SMTP/Resend), WhatsApp (Meta/Evolution) e Push (ntfy). Até $max arquivos, máx. 5 MB por arquivo e 8 MB no total.',
    'Supported on Email (SMTP/Resend), WhatsApp (Meta/Evolution), and Push (ntfy). Up to $max files, max 5 MB per file and 8 MB total.',
  );
  String maxAttachmentsWarning(int max) =>
      t('Limite de $max arquivos atingido.', 'Limit of $max files reached.');
  String emptyFileWarning(String name) => t(
    '"$name" está vazio e foi ignorado.',
    '"$name" is empty and was skipped.',
  );
  String fileTooLargeWarning(String name) =>
      t('"$name" excede 5 MB.', '"$name" exceeds 5 MB.');
  String totalSizeWarning(String name) => t(
    '"$name" ultrapassaria o limite total de 8 MB.',
    '"$name" would exceed the 8 MB total limit.',
  );
  String readFilesError(Object ex) =>
      t('Erro ao ler arquivo(s): $ex', 'Error reading file(s): $ex');
  String get metadataHeading =>
      t('Metadados extras (opcional)', 'Extra metadata (optional)');
  String get addKeyBtn => t('Adicionar chave', 'Add key');
  String get metadataHelper => t(
    'Ex.: priority/tags para ntfy ou chaves customizadas para FCM/Webhook.',
    'e.g. priority/tags for ntfy or custom keys for FCM/Webhook.',
  );
  String get keyLabel => t('Chave', 'Key');
  String get valueLabel => t('Valor', 'Value');
  String queueBatchBtn(int count) =>
      t('Enfileirar ($count destinatários)', 'Queue ($count recipients)');
  String get queueSingleBtn =>
      t('Enfileirar Notificação', 'Queue Notification');
  String batchQueuedToast(int count) => t(
    '$count notificações enfileiradas no RabbitMQ!',
    '$count notifications queued in RabbitMQ!',
  );
  String get singleQueuedToast => t(
    'Notificação aceita e enfileirada no RabbitMQ!',
    'Notification accepted and queued in RabbitMQ!',
  );
  String get acceptedHeading =>
      t('Aceito pela API (202 Accepted)', 'Accepted by API (202 Accepted)');
  String get trackInLogs => t('Acompanhar nos Logs', 'Track in Logs');

  // Sample notification content
  String get sampleEmailDest =>
      t('destinatario@exemplo.com', 'recipient@example.com');
  String get sampleEmailSubject => t(
    'Bem-vindo ao RSS Notification Engine',
    'Welcome to RSS Notification Engine',
  );
  String get sampleEmailHtml => t(
    '<h2>Olá!</h2><p>Esta é uma notificação enviada via <strong>RSS Notification Engine</strong>.</p>',
    '<h2>Hello!</h2><p>This notification was sent via <strong>RSS Notification Engine</strong>.</p>',
  );
  String get sampleEmailText => t(
    'Olá! Esta é uma notificação enviada via RSS Notification Engine.',
    'Hello! This notification was sent via RSS Notification Engine.',
  );
  String get samplePushSubject => t('Alerta do Sistema', 'System Alert');
  String get samplePushBody => t(
    'Deploy concluído com sucesso no ambiente!',
    'Deployment completed successfully!',
  );
  String get sampleWhatsappBody => t(
    'Olá! Seu pedido #1024 foi confirmado e está em preparação.',
    'Hello! Your order #1024 has been confirmed and is being prepared.',
  );
  String get sampleSmsBody => t(
    'Seu código de verificação RSS é 482910.',
    'Your RSS verification code is 482910.',
  );

  // Providers page
  String get demoReadOnlyBanner => t(
    'Modo demonstração (GitHub): criação, edição, remoção e visualização de chaves/credenciais dos provedores estão bloqueadas neste ambiente.',
    'Demo mode (GitHub): creating, editing, deleting, and viewing provider keys/credentials are locked in this environment.',
  );
  String get allChannels => t('Todos os canais', 'All channels');
  String get newProvider => t('Novo Provedor', 'New Provider');
  String get refreshList => t('Atualizar lista', 'Refresh list');
  String get noProvidersTitle =>
      t('Nenhum provedor cadastrado', 'No providers configured');
  String get noProvidersReadOnlySub => t(
    'Nenhum provedor disponível neste canal no momento.',
    'No providers available for this channel right now.',
  );
  String get noProvidersSub => t(
    'Cadastre um provedor no MongoDB para habilitar envios neste canal.',
    'Register a provider in MongoDB to enable deliveries on this channel.',
  );
  String get registerProviderBtn =>
      t('Cadastrar Provedor', 'Register Provider');
  String priorityBadge(int p) => t('Prioridade $p', 'Priority $p');
  String get attachmentsChip => t('Anexos', 'Attachments');
  String get activeLabel => t('Ativo', 'Active');
  String get inactiveLabel => t('Inativo', 'Inactive');
  String get smsMockProviderNotice => t(
    'SMS real indisponível: não existe provedor 100% gratuito contínuo para SMS. Este canal funciona em modo simulado (Mock) apenas para demonstração.',
    'Real SMS unavailable: there is no continuously 100% free SMS provider. This channel runs in simulated (Mock) mode for demonstration only.',
  );
  String get hiddenKeysNotice => t(
    'Chaves e configurações ocultas no modo demonstração',
    'Keys and settings are hidden in demo mode',
  );
  String get copyWebhookTooltip =>
      t('Copiar URL do webhook', 'Copy webhook URL');
  String get webhookCopiedToast =>
      t('URL de webhook copiada!', 'Webhook URL copied!');
  String get testSendBtn => t('Testar envio', 'Test send');
  String providerCreatedToast(String code) => t(
    'Provedor "$code" cadastrado no MongoDB!',
    'Provider "$code" registered in MongoDB!',
  );
  String providerUpdatedToast(String code) =>
      t('Provedor "$code" atualizado!', 'Provider "$code" updated!');
  String toggleStatusError(Object ex) =>
      t('Erro ao alterar status: $ex', 'Error changing status: $ex');
  String get deleteProviderTitle => t('Remover provedor', 'Remove provider');
  String deleteProviderConfirm(String name, String code) => t(
    'Tem certeza que deseja excluir o provedor "$name" ($code) do MongoDB?',
    'Are you sure you want to delete provider "$name" ($code) from MongoDB?',
  );
  String providerDeletedToast(String code) =>
      t('Provedor "$code" removido.', 'Provider "$code" removed.');
  String deleteProviderError(Object ex) =>
      t('Erro ao remover: $ex', 'Error deleting: $ex');

  // Provider form dialog
  String get editProviderTitle => t('Editar Provedor', 'Edit Provider');
  String get codeFieldLabel => t('Código único *', 'Unique code *');
  String get codeFieldHint => t('ex.: resend-prod', 'e.g. resend-prod');
  String get codeRequiredError => t('Informe o código', 'Enter the code');
  String get nameFieldLabel => t('Nome amigável *', 'Display name *');
  String get nameFieldHint => t('ex.: Resend Produção', 'e.g. Resend Prod');
  String get nameRequiredError => t('Informe o nome', 'Enter the name');
  String get channelFieldLabel => t('Canal *', 'Channel *');
  String get typeFieldLabel => t('Tipo / Estratégia *', 'Type / Strategy *');
  String get webhookPlaceholderCode =>
      t('<codigo-do-provedor>', '<provider-code>');
  String get webhookBannerHeading => t(
    'Endpoint de Webhook de retorno (cadastre no painel do provedor):',
    'Inbound Webhook endpoint (configure in your provider dashboard):',
  );
  String get priorityLabel => t('Prioridade', 'Priority');
  String get priorityHelper => t('Menor = tenta 1º', 'Lower = tried 1st');
  String get priorityError => t('Valor >= 0', 'Value >= 0');
  String get enabledTitle => t('Habilitado', 'Enabled');
  String get enabledSubtitle =>
      t('Participa do roteamento/fallback', 'Included in routing/fallback');
  String get descFieldLabel =>
      t('Descrição (opcional)', 'Description (optional)');
  String get descFieldHint => t(
    'Notas sobre o ambiente ou finalidade',
    'Notes about environment or purpose',
  );
  String providerSettingsHeading(String typeApi) =>
      t('Configurações do Provedor ($typeApi)', 'Provider Settings ($typeApi)');
  String get extraFieldBtn => t('Campo extra', 'Extra field');
  String get maskedSecretsNote => t(
    'Segredos já salvos aparecem mascarados (****). Mantenha mascarado ou vazio para preservar o valor criptografado no MongoDB.',
    'Previously saved secrets appear masked (****). Leave masked or blank to preserve the encrypted value in MongoDB.',
  );
  String get noRequiredKeysNote => t(
    'Este tipo de provedor não exige chaves obrigatórias.',
    'This provider type requires no mandatory keys.',
  );
  String settingFieldLabel(String key, bool isRequired, bool isSecret) {
    final reqPart = isRequired ? ' *' : t(' (opcional)', ' (optional)');
    final secPart = isSecret ? t(' • criptografado', ' • encrypted') : '';
    return '$key$reqPart$secPart';
  }

  String settingRequiredError(String typeApi) =>
      t('Campo obrigatório para $typeApi', 'Required field for $typeApi');
  String get extraKeyLabel => t('Chave extra', 'Extra key');
  String get extraKeyHint => t('ex.: auth / starttls', 'e.g. auth / starttls');
  String get removeFieldTooltip => t('Remover campo', 'Remove field');
  String get updateBtn => t('Atualizar', 'Update');
  String get registerBtn => t('Cadastrar', 'Create');

  SettingFieldMeta? settingMeta(ProviderType type, String key) {
    switch (key) {
      case 'baseUrl':
        return switch (type) {
          ProviderType.resend => SettingFieldMeta(
            hint: 'https://api.resend.com',
            helper: t(
              'Deixe vazio para usar https://api.resend.com (útil apenas para proxy ou mock).',
              'Leave empty to use https://api.resend.com (only needed for proxy or mock).',
            ),
          ),
          ProviderType.ntfy => SettingFieldMeta(
            hint: 'https://ntfy.sh',
            helper: t(
              'URL do servidor ntfy (ex.: https://ntfy.sh ou http://localhost:8090 no Docker).',
              'ntfy server URL (e.g. https://ntfy.sh or http://localhost:8090 in Docker).',
            ),
          ),
          ProviderType.fcm => SettingFieldMeta(
            hint: 'https://fcm.googleapis.com',
            helper: t(
              'Deixe vazio para usar o endpoint oficial https://fcm.googleapis.com.',
              'Leave empty to use the official https://fcm.googleapis.com endpoint.',
            ),
          ),
          ProviderType.metaWhatsapp => SettingFieldMeta(
            hint: 'https://graph.facebook.com',
            helper: t(
              'Deixe vazio para usar o endpoint oficial https://graph.facebook.com.',
              'Leave empty to use the official https://graph.facebook.com endpoint.',
            ),
          ),
          ProviderType.evolutionApi => SettingFieldMeta(
            hint: t(
              'https://sua-evolution.exemplo.com',
              'https://your-evolution.example.com',
            ),
            helper: t(
              'URL base onde sua instância da Evolution API está rodando.',
              'Base URL where your Evolution API instance is running.',
            ),
          ),
          ProviderType.twilio => SettingFieldMeta(
            hint: 'https://api.twilio.com',
            helper: t(
              'Deixe vazio para usar o endpoint oficial https://api.twilio.com.',
              'Leave empty to use the official https://api.twilio.com endpoint.',
            ),
          ),
          _ => SettingFieldMeta(
            helper: t(
              'URL base opcional para sobrescrever o endpoint padrão.',
              'Optional base URL to override the default endpoint.',
            ),
          ),
        };
      case 'apiKey':
        return switch (type) {
          ProviderType.resend => SettingFieldMeta(
            hint: 're_...',
            helper: t(
              'Chave gerada em Resend → API Keys (permissão Sending access).',
              'Key created in Resend → API Keys (Sending access permission).',
            ),
          ),
          ProviderType.evolutionApi => SettingFieldMeta(
            helper: t(
              'Chave global ou da instância configurada na Evolution API.',
              'Global or instance API key configured in Evolution API.',
            ),
          ),
          _ => SettingFieldMeta(
            helper: t(
              'Chave de autenticação da API.',
              'API authentication key.',
            ),
          ),
        };
      case 'from':
        return switch (type) {
          ProviderType.resend => SettingFieldMeta(
            hint: 'onboarding@resend.dev',
            helper: t(
              'Remetente verificado. Sem domínio próprio, use onboarding@resend.dev.',
              'Verified sender. Without a custom domain, use onboarding@resend.dev.',
            ),
          ),
          _ => SettingFieldMeta(
            hint: t('no-reply@seudominio.com', 'no-reply@yourdomain.com'),
            helper: t(
              'Endereço de e-mail exibido como remetente.',
              'Email address shown as the sender.',
            ),
          ),
        };
      case 'host':
        return SettingFieldMeta(
          hint: t(
            'smtp-relay.brevo.com ou localhost',
            'smtp-relay.brevo.com or localhost',
          ),
          helper: t(
            'Servidor SMTP (ex.: smtp.gmail.com, smtp-relay.brevo.com, localhost).',
            'SMTP host (e.g. smtp.gmail.com, smtp-relay.brevo.com, localhost).',
          ),
        );
      case 'port':
        return SettingFieldMeta(
          hint: t(
            '587 (STARTTLS), 465 (SSL) ou 1025 (Mailpit)',
            '587 (STARTTLS), 465 (SSL), or 1025 (Mailpit)',
          ),
          helper: t('Porta TCP do servidor SMTP.', 'SMTP server TCP port.'),
        );
      case 'username':
        return SettingFieldMeta(
          helper: t(
            'Usuário/login SMTP (obrigatório quando auth=true).',
            'SMTP username/login (required when auth=true).',
          ),
        );
      case 'password':
        return SettingFieldMeta(
          helper: t(
            'Senha ou App Password / SMTP Key do servidor SMTP.',
            'SMTP password, App Password, or SMTP Key.',
          ),
        );
      case 'auth':
        return SettingFieldMeta(
          hint: t('true ou false', 'true or false'),
          helper: t(
            'Ativa autenticação SMTP (true para Gmail/Brevo, false para Mailpit).',
            'Enables SMTP auth (true for Gmail/Brevo, false for Mailpit).',
          ),
        );
      case 'starttls':
        return SettingFieldMeta(
          hint: t('true ou false', 'true or false'),
          helper: t(
            'Ativa criptografia STARTTLS (geralmente true na porta 587).',
            'Enables STARTTLS encryption (usually true on port 587).',
          ),
        );
      case 'ssl':
        return SettingFieldMeta(
          hint: t('true ou false', 'true or false'),
          helper: t(
            'Ativa SSL direto (geralmente true apenas na porta 465).',
            'Enables direct SSL (usually true only on port 465).',
          ),
        );
      case 'webhookSecret':
        return switch (type) {
          ProviderType.resend => SettingFieldMeta(
            hint: 'whsec_...',
            helper: t(
              'Signing Secret do webhook no Resend para validar assinaturas Svix.',
              'Resend webhook Signing Secret to verify Svix signatures.',
            ),
          ),
          ProviderType.metaWhatsapp => SettingFieldMeta(
            helper: t(
              'App Secret (Meta → Configurações → Básico) para validar X-Hub-Signature-256.',
              'App Secret (Meta → Settings → Basic) to verify X-Hub-Signature-256.',
            ),
          ),
          ProviderType.evolutionApi => SettingFieldMeta(
            helper: t(
              'Token enviado nos headers apikey ou X-Webhook-Secret nos callbacks.',
              'Token sent in apikey or X-Webhook-Secret callback headers.',
            ),
          ),
          _ => SettingFieldMeta(
            helper: t(
              'Segredo opcional validado nos headers X-Webhook-Secret ou X-Webhook-Signature.',
              'Optional secret validated in X-Webhook-Secret or X-Webhook-Signature headers.',
            ),
          ),
        };
      case 'webhookVerifyToken':
        return SettingFieldMeta(
          hint: t('ex.: rss-meta-verify-2026', 'e.g. rss-meta-verify-2026'),
          helper: t(
            'Token livre que você define aqui e repete na Meta para validar o GET hub.verify_token.',
            'Custom token defined here and in Meta to validate GET hub.verify_token.',
          ),
        );
      case 'phoneNumberId':
        return SettingFieldMeta(
          hint: t('ex.: 104829104829104', 'e.g. 104829104829104'),
          helper: t(
            'ID do número de telefone (WhatsApp → Configuração da API na Meta).',
            'Phone number ID (WhatsApp → API Setup in Meta).',
          ),
        );
      case 'accessToken':
        return switch (type) {
          ProviderType.metaWhatsapp => SettingFieldMeta(
            hint: 'EAAG...',
            helper: t(
              'Token de acesso da Cloud API da Meta (temporário ou System User).',
              'Meta Cloud API access token (temporary or System User).',
            ),
          ),
          ProviderType.fcm => SettingFieldMeta(
            helper: t(
              'Token OAuth2 Bearer com escopo firebase.messaging.',
              'OAuth2 Bearer token with firebase.messaging scope.',
            ),
          ),
          ProviderType.ntfy => SettingFieldMeta(
            hint: 'tk_...',
            helper: t(
              'Token Bearer opcional caso seu tópico/servidor ntfy exija autenticação.',
              'Optional Bearer token if your ntfy topic/server requires auth.',
            ),
          ),
          _ => SettingFieldMeta(
            helper: t(
              'Token de acesso Bearer do provedor.',
              'Provider Bearer access token.',
            ),
          ),
        };
      case 'apiVersion':
        return SettingFieldMeta(
          hint: 'v21.0',
          helper: t(
            'Versão da Graph API da Meta. Deixe vazio para usar o padrão (v21.0).',
            'Meta Graph API version. Leave empty for default (v21.0).',
          ),
        );
      case 'projectId':
        return SettingFieldMeta(
          hint: t('meu-projeto-firebase', 'my-firebase-project'),
          helper: t(
            'ID do projeto no Firebase Console (usado na URL do FCM HTTP v1).',
            'Firebase Console project ID (used in the FCM HTTP v1 URL).',
          ),
        );
      case 'defaultPriority':
        return SettingFieldMeta(
          hint: t(
            'min, low, default, high ou urgent',
            'min, low, default, high, or urgent',
          ),
          helper: t(
            'Prioridade padrão das notificações push no ntfy.',
            'Default push notification priority in ntfy.',
          ),
        );
      case 'instance':
        return SettingFieldMeta(
          hint: t('ex.: principal', 'e.g. main'),
          helper: t(
            'Nome da instância conectada na Evolution API.',
            'Connected instance name in Evolution API.',
          ),
        );
      case 'accountSid':
        return SettingFieldMeta(
          hint: 'AC...',
          helper: t(
            'Account SID disponível no painel inicial do Twilio.',
            'Account SID found on your Twilio Console home page.',
          ),
        );
      case 'authToken':
        return SettingFieldMeta(
          helper: t(
            'Auth Token do Twilio (usado no envio e para validar X-Twilio-Signature).',
            'Twilio Auth Token (used to send and verify X-Twilio-Signature).',
          ),
        );
      case 'fromNumber':
        return SettingFieldMeta(
          hint: '+15551234567',
          helper: t(
            'Número remetente Twilio em formato E.164.',
            'Twilio sender number in E.164 format.',
          ),
        );
      case 'statusCallbackUrl':
        return SettingFieldMeta(
          hint: t(
            'https://sua-api/v1/webhooks/twilio-sms',
            'https://your-api/v1/webhooks/twilio-sms',
          ),
          helper: t(
            'URL pública enviada ao Twilio para receber callbacks de entrega (copie acima).',
            'Public URL sent to Twilio for delivery callbacks (copy above).',
          ),
        );
      case 'url':
        return SettingFieldMeta(
          hint: t(
            'https://seu-webhook.exemplo.com/notify',
            'https://your-webhook.example.com/notify',
          ),
          helper: t(
            'Endpoint HTTP POST que receberá o JSON da notificação.',
            'HTTP POST endpoint that will receive the notification JSON.',
          ),
        );
      case 'authHeader':
        return SettingFieldMeta(
          hint: t('Authorization ou X-API-Key', 'Authorization or X-API-Key'),
          helper: t(
            'Nome do header de autenticação enviado no POST do webhook.',
            'Authentication header name sent in the webhook POST.',
          ),
        );
      case 'authValue':
        return SettingFieldMeta(
          hint: t('Bearer seu-token', 'Bearer your-token'),
          helper: t(
            'Valor do header de autenticação enviado no POST do webhook.',
            'Authentication header value sent in the webhook POST.',
          ),
        );
      case 'simulateFailure':
        return SettingFieldMeta(
          hint: t('true ou false', 'true or false'),
          helper: t(
            'Se true, o Mock força erro proposital para testar retry, fallback e DLQ.',
            'When true, Mock forces an intentional failure to test retry, fallback, and DLQ.',
          ),
        );
      default:
        return null;
    }
  }

  // Provider test dialog
  String testProviderTitle(String code) =>
      t('Testar Provedor: $code', 'Test Provider: $code');
  String testProviderDesc(String typeLabel, String channelLabel) => t(
    'Dispara um envio síncrono diretamente pelo adaptador $typeLabel ($channelLabel), sem passar pela fila RabbitMQ.',
    'Sends a synchronous test directly through the $typeLabel ($channelLabel) adapter, bypassing RabbitMQ.',
  );
  String get testDestLabel => t('Destino *', 'Destination *');
  String get testDestError => t('Informe o destino', 'Enter the destination');
  String get testSubjectLabel =>
      t('Assunto / Título (opcional)', 'Subject / Title (optional)');
  String get testSubjectDefault => t(
    'Teste de conectividade RSS Notification Engine',
    'RSS Notification Engine connectivity test',
  );
  String get testMessageLabel => t('Mensagem de teste *', 'Test message *');
  String get testMessageDefault => t(
    'Mensagem de validação síncrona disparada pelo painel Flutter Web.',
    'Synchronous validation message dispatched from the Flutter Web dashboard.',
  );
  String get testMessageError => t('Informe a mensagem', 'Enter the message');
  String get testSuccessTitle =>
      t('Envio de teste bem-sucedido!', 'Test delivery succeeded!');
  String testResponsePrefix(String raw) =>
      t('Resposta: $raw', 'Response: $raw');
  String get runTestBtn => t('Disparar Teste', 'Run Test');

  // Logs page
  String get filterChannelLabel => t('Canal', 'Channel');
  String get filterStatusLabel => t('Status', 'Status');
  String get filterDestLabel => t('Destinatário', 'Recipient');
  String get filterDestHint =>
      t('Filtrar por destino', 'Filter by destination');
  String get filterSendIdHint => t('Filtrar por lote', 'Filter by batch');
  String get noLogsTitle => t('Nenhum log encontrado', 'No logs found');
  String get noLogsSub => t(
    'Envie uma notificação ou ajuste os filtros para visualizar registros.',
    'Send a notification or adjust filters to view delivery records.',
  );
  String attachmentsCountChip(int count) =>
      t('$count anexo(s)', '$count attachment${count == 1 ? '' : 's'}');
  String get noContentPlaceholder => t('(sem conteúdo)', '(no content)');
  String attemptsLabel(int count, int max) =>
      t('Tentativas: $count/$max', 'Attempts: $count/$max');
  String paginationSummary(int total, int page, int totalPages) => t(
    'Total: $total registro(s) • Página $page de $totalPages',
    'Total: $total record${total == 1 ? '' : 's'} • Page $page of $totalPages',
  );
  String get previousPage => t('Anterior', 'Previous');
  String get nextPage => t('Próxima', 'Next');
  String get replayQueuedToast => t(
    'Notificação reenfileirada para reprocessamento!',
    'Notification requeued for reprocessing!',
  );

  // Log detail dialog
  String get detailRecipient => t('Destinatário', 'Recipient');
  String get detailRequestedProvider =>
      t('Provedor solicitado', 'Requested provider');
  String get detailUsedProvider => t('Provedor utilizado', 'Used provider');
  String get detailCreatedAt => t('Criado em', 'Created at');
  String get detailSentAt => t('Enviado ao provedor', 'Sent to provider');
  String get detailDeliveredAt =>
      t('Entregue (webhook)', 'Delivered (webhook)');
  String get detailReadAt => t('Lida (webhook)', 'Read (webhook)');
  String detailLastError(String err) =>
      t('Último erro: $err', 'Last error: $err');
  String get detailContentHeading => t('Conteúdo', 'Content');
  String detailSubjectLine(String subj) =>
      t('Assunto: $subj', 'Subject: $subj');
  String get noBodyPlaceholder => t('(sem corpo)', '(no body)');
  String detailAttachmentsHeading(int count) =>
      t('Anexos ($count)', 'Attachments ($count)');
  String detailAttachmentsSummary(int count) => t(
    '$count arquivo(s) anexado(s) neste envio.',
    '$count file${count == 1 ? '' : 's'} attached to this delivery.',
  );
  String detailAttemptsHeading(int count) =>
      t('Histórico de Tentativas ($count)', 'Delivery Attempts ($count)');
  String detailWebhooksHeading(int count) =>
      t('Eventos de Webhook ($count)', 'Webhook Events ($count)');
  String get replayOverrideLabel => t(
    'Override de provedor para Replay (opcional)',
    'Provider override for Replay (optional)',
  );
  String get replayOverrideHint => t(
    'Ex.: smtp-mailpit ou deixe vazio para padrão',
    'e.g. smtp-mailpit or leave blank for default',
  );
  String get replayActionBtn => t('Reprocessar (Replay)', 'Reprocess (Replay)');

  // Settings dialog
  String get settingsTitle =>
      t('Configurações de Conexão', 'Connection Settings');
  String get settingsDesc => t(
    'Configure o endereço da API e, se o ambiente exigir autenticação, a chave X-API-Key. Os valores ficam salvos apenas no navegador.',
    'Configure the API base URL and, if required by your environment, the X-API-Key. Values are stored locally in your browser only.',
  );
  String get apiBaseUrlLabel => t('URL Base da API', 'API Base URL');
  String get apiKeyLabel => t('X-API-Key (opcional)', 'X-API-Key (optional)');
  String get apiKeyHint => t(
    'Deixe em branco se desabilitada no backend',
    'Leave blank if disabled on the backend',
  );
  String get showTooltip => t('Mostrar', 'Show');
  String get hideTooltip => t('Ocultar', 'Hide');
  String get testHealthBtn =>
      t('Testar /actuator/health', 'Test /actuator/health');
  String get connectedLabel => t('Conectado!', 'Connected!');
  String get noResponseLabel => t('Sem resposta', 'No response');
  String get restoreDefaultsBtn => t('Restaurar padrão', 'Restore defaults');
}
