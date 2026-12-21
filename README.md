# Clareia

**Site:** https://clareia.coreapp.workers.dev
**Download (APK):** https://github.com/Lucasvdlk10/clareia/releases

## Português

Clareia é um aplicativo Android de finanças pessoais **local e privado**: seus lançamentos ficam no seu celular, sem conta, sem servidor e sem IA remota.

### O que ele faz

- Lançamentos por texto: conte o que gastou ou recebeu ("gastei 35 no mercado e recebi 100 de freela") e o app separa os valores para você revisar antes de confirmar.
- Ditado por voz no aparelho (Android 12+, com reconhecimento local em português instalado; o botão só aparece com suporte).
- Sugestões de compras e Pix a partir de notificações, somente se você autorizar o acesso. Pode haver omissões ou duplicidades; você revisa cada sugestão antes de lançar.
- Contas a pagar com vencimento, saldo do mês e histórico consultável até em modo avião.
- Bloqueio com biometria ou PIN do Android ao voltar do segundo plano.
- Exportação de um mês em PDF e dos lançamentos em JSON.

### Privacidade

- O banco de dados fica dentro do app, no aparelho.
- Sem chave, sem OAuth, sem IA remota e sem leitura de e-mail. O Gemini Nano é opcional e só usa o AICore se o modelo já estiver disponível no aparelho.
- A leitura de notificações é opcional e pode ser desligada e revogada no sistema a qualquer momento. O Android concede acesso amplo a notificações; a beta filtra apenas os pacotes selecionados.
- PDF e JSON exportados são arquivos legíveis, não um mecanismo de restauração. Evite pastas sincronizadas se quiser mantê-los só no aparelho.

### Instalação

1. Baixe o APK na página de releases: https://github.com/Lucasvdlk10/clareia/releases
2. Abra o arquivo no celular (Android 10 ou superior) e permita a instalação.
3. Confira a integridade, se quiser: SHA-256 da versão 0.8.0-beta é `ca3d3cd331d491e3955dbf7aa148466237344604101172e5e0e20e0ea86cd452`.

### Limitações da beta 0.8.0

- É uma versão beta, de instalação independente: **não substitui a versão 0.7.4 nem importa o histórico dela**. Não remova a instalação antiga se quiser manter aqueles dados.
- **Sem backup automático.** Se desinstalar a beta ou limpar os dados, o banco dela é perdido.
- A lista de contas abertas e a fila de revisão não são exportadas no PDF/JSON.
- Valores no texto podem precisar estar em algarismos, e datas devem ser conferidas na revisão.
- Não há movimentação bancária: o app registra, não paga nem recebe.

### Estrutura do repositório

- `android/` — código-fonte do app Android (Kotlin).
- `site/` — código-fonte do site (React + Vite), publicado em https://clareia.coreapp.workers.dev

---

## English

Clareia is a **local, private** personal finance Android app: your entries stay on your phone, with no account, no server and no remote AI.

### Features

- Text entries: type what you spent or received and the app splits the amounts for you to review before confirming.
- On-device voice dictation (Android 12+, with local Portuguese speech recognition installed; the button only appears when supported).
- Purchase and Pix suggestions from notifications, only if you grant access. There may be omissions or duplicates; you review every suggestion before saving.
- Bills with due dates, monthly balance and history available even in airplane mode.
- Biometric or Android PIN lock when returning from the background.
- Export a month as PDF and entries as JSON.

### Privacy

- The database lives inside the app, on the device.
- No API key, no OAuth, no remote AI and no email reading. Gemini Nano is optional and only uses AICore if the model is already available on the device.
- Notification reading is optional and can be turned off and revoked in system settings at any time. Android grants broad notification access; the beta filters only selected packages.
- Exported PDF and JSON files are readable documents, not a restore mechanism. Avoid synced folders if you want to keep them only on the device.

### Installation

1. Download the APK from the releases page: https://github.com/Lucasvdlk10/clareia/releases
2. Open the file on your phone (Android 10 or newer) and allow installation.
3. Verify integrity if you wish: SHA-256 for version 0.8.0-beta is `ca3d3cd331d491e3955dbf7aa148466237344604101172e5e0e20e0ea86cd452`.

### Beta 0.8.0 limitations

- This is a beta with independent installation: **it does not replace version 0.7.4 nor import its history**. Keep the old installation if you want to preserve that data.
- **No automatic backup.** Uninstalling the beta or clearing its data deletes its database.
- Open bills list and the review queue are not included in PDF/JSON exports.
- Amounts in text may need to be written as digits, and dates should be checked during review.
- There is no bank movement: the app records, it does not pay or receive money.

### Repository structure

- `android/` — Android app source code (Kotlin).
- `site/` — website source code (React + Vite), published at https://clareia.coreapp.workers.dev
