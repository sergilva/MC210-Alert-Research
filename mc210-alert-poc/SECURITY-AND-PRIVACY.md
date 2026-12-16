# MC210 Alert — segurança e privacidade

## Finalidade
A MC210 Alert identifica notificações de deteção emitidas pela aplicação MERCUSYS e apresenta uma notificação própria, reutilizando, quando disponível, a ação original da notificação. A versão 0.6.0 remove o diagnóstico de Acessibilidade introduzido experimentalmente na 0.5.0.

## Acesso às notificações
O Android exige que o utilizador conceda acesso especial às notificações. Esse acesso é amplo: o Android pode entregar ao serviço callbacks relativos a notificações de várias aplicações.

O serviço verifica primeiro o nome do pacote de origem. Só quando este é exatamente `com.mercusys.halo` consulta o título e o texto da notificação. Para qualquer outro pacote, regressa imediatamente, sem consultar o conteúdo da notificação.

## Acessibilidade
A versão 0.6.0:
- não declara qualquer `AccessibilityService`;
- não declara a permissão `BIND_ACCESSIBILITY_SERVICE`;
- não solicita acesso às Definições de Acessibilidade;
- não observa nem automatiza a interface da aplicação MERCUSYS.

O código e o manifesto da versão foram alterados para remover o serviço de diagnóstico introduzido na versão 0.5.0.

## Tratamento dos dados
Na versão de código aqui revista:
- O manifesto não declara a permissão Android `INTERNET`.
- Não foi identificada uma implementação de envio de dados para um servidor no código da aplicação.
- O texto, título e corpo das notificações não são persistidos.
- Para correlação, são guardados localmente apenas o segundo do evento (epoch seconds) e dois indicadores de tipo (movimento/pessoa), num máximo de 200 eventos e com retenção de sete dias.
- Não são recolhidos Device ID, endereço MAC, credenciais ou palavras-passe.
- O `PendingIntent` original da MERCUSYS é reutilizado quando existe.

## Permissões e componentes
- `POST_NOTIFICATIONS`: necessária no Android 13 ou posterior para apresentar notificações próprias.
- `BIND_NOTIFICATION_LISTENER_SERVICE`: requisito de proteção do serviço de notificações.
- Não existe serviço de Acessibilidade nesta versão.
- A atividade principal é exportada para poder ser aberta pelo launcher.
- O serviço de notificações é protegido pela permissão de ligação correspondente do Android.

## Google Play Protect e distribuição
A assinatura APK válida, por si só, não elimina todos os avisos ou bloqueios do Play Protect relativos a aplicações distribuídas fora da Google Play. A versão 0.6.0 remove a autorização de Acessibilidade acrescentada na 0.5.0, mas não é possível garantir antecipadamente que o Play Protect deixará de apresentar um aviso: a autorização de acesso às notificações continua a ser sensível. Não se deve desativar o Play Protect nem contornar avisos do sistema.

## Limitações e estado de validação
A versão 0.6.0:
- mantém a receção de notificações e a reutilização da ação original, já testadas no dispositivo na versão 0.4.0;
- ainda não descarrega gravações da microSD;
- não clica nem automatiza a interface MERCUSYS;
- requer nova compilação, instalação e teste no Pixel antes de ser considerada validada.
