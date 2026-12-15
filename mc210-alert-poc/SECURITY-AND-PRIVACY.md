# MC210 Alert — segurança e privacidade

## Finalidade
A MC210 Alert é uma aplicação auxiliar experimental que identifica notificações de deteção emitidas pela aplicação MERCUSYS e apresenta uma notificação própria, reutilizando, quando disponível, a ação original da notificação.

## Acesso às notificações
O Android exige que o utilizador conceda acesso especial às notificações. Esse acesso é amplo: o Android pode entregar ao serviço callbacks relativos a notificações de várias aplicações.

O serviço verifica primeiro o nome do pacote de origem. Só quando este é exatamente `com.mercusys.halo` consulta o título e o texto da notificação. Para qualquer outro pacote, regressa imediatamente, sem consultar o conteúdo da notificação.

O acesso continua a ser tecnicamente abrangente, apesar do filtro no código. O utilizador deve conceder esta autorização conscientemente nas definições do Android e pode revogá-la a qualquer momento.

## Tratamento dos dados
Na versão de código aqui revista:
- O manifesto da aplicação não declara a permissão Android `INTERNET`.
- Não foi identificada uma implementação de envio de dados para um servidor no código da aplicação.
- O texto, título e corpo das notificações não são persistidos.
- Para correlação futura, são guardados localmente apenas o segundo do evento (epoch seconds) e dois indicadores de tipo (movimento/pessoa), num máximo de 200 eventos e com retenção de sete dias.
- Não são recolhidos Device ID, endereço MAC, credenciais ou palavras-passe.
- O título e o texto de notificações da MERCUSYS são usados em memória para reconhecer movimento/pessoa e apresentar o aviso espelhado.
- Os registos de diagnóstico não incluem o conteúdo da notificação, o pacote criador do `PendingIntent` ou o UID desse criador.
- A aplicação reutiliza, quando existe, o `PendingIntent` fornecido pela MERCUSYS. Ao tocar no aviso espelhado, o Android encaminha a ação para o destino definido pela aplicação de origem.

O manifesto não declara visibilidade de pacotes através de `<queries>`; essa declaração foi removida por não ser necessária ao código actual.

## Permissões e componentes
- `POST_NOTIFICATIONS`: necessária no Android 13 ou posterior para apresentar as notificações próprias da MC210 Alert.
- `BIND_NOTIFICATION_LISTENER_SERVICE`: declarada como requisito de proteção do serviço para que o Android controle a ligação ao Notification Listener. O utilizador tem de conceder separadamente o acesso especial nas definições do sistema.
- A atividade principal é exportada para poder ser aberta pelo launcher.
- O serviço é exportado com a proteção `BIND_NOTIFICATION_LISTENER_SERVICE`, conforme exigido para o Android o poder ligar.

## Google Play Protect e distribuição
A Google documenta que aplicações instaladas directamente a partir de fontes externas (por exemplo, browser ou gestor de ficheiros) que usem permissões sensíveis como `NOTIFICATION_LISTENER` podem ser automaticamente bloqueadas em determinados mercados. A assinatura APK válida, por si só, não elimina esta regra.

Documentação oficial: [Developer Guidance for Google Play Protect Warnings](https://developers.google.com/android/play-protect/warning-dev-guidance).

A remoção de permissões desnecessárias e o filtro de origem melhoram a minimização de dados, mas não retiram a necessidade funcional do acesso às notificações. A distribuição através do Google Play pode ser uma via a avaliar, mas não garante aprovação: a Google avalia se a finalidade e o uso do Notification Listener são permitidos, se existe divulgação clara e consentimento explícito e se a aplicação cumpre todas as políticas aplicáveis.

## Limitações e estado de validação
Esta versão 0.4.0 é uma base experimental de correlação:
- Ainda não descarrega gravações da microSD.
- O teste real anterior confirmou que o `PendingIntent` espelhado abre a gravação correspondente quando tocado pelo utilizador.
- A correlação automática usa o segundo exacto extraído do texto da notificação; eventos com horas diferentes não são fundidos.
- A revisão descrita é uma inspecção do código-fonte disponível, não uma auditoria independente, certificação de segurança, análise dinâmica completa ou aprovação da Google.
- A nova compilação e os testes unitários têm de terminar com sucesso antes da instalação no Pixel 10 Pro.
