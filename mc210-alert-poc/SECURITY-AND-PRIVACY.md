# MC210 Alert — segurança e privacidade

## Finalidade
A MC210 Alert identifica notificações de deteção emitidas pela aplicação MERCUSYS e apresenta uma notificação própria, reutilizando, quando disponível, a ação original da notificação. A versão 0.5.0 acrescenta um diagnóstico opcional e local da estrutura da interface MERCUSYS, como etapa preparatória para estudar a exportação do vídeo.

## Acesso às notificações
O Android exige que o utilizador conceda acesso especial às notificações. Esse acesso é amplo: o Android pode entregar ao serviço callbacks relativos a notificações de várias aplicações.

O serviço verifica primeiro o nome do pacote de origem. Só quando este é exatamente `com.mercusys.halo` consulta o título e o texto da notificação. Para qualquer outro pacote, regressa imediatamente, sem consultar o conteúdo da notificação.

## Diagnóstico opcional de acessibilidade
O serviço `MercusysUiProbeService` só é iniciado depois de o utilizador o ativar expressamente nas Definições de Acessibilidade do Android. A configuração declara o pacote `com.mercusys.halo` como único pacote observado.

Quando a interface MERCUSYS está visível, o serviço recolhe apenas:
- nomes das classes dos elementos;
- IDs de recursos Android, quando disponibilizados pela aplicação;
- estados clicável/ativo;
- posições dos elementos no ecrã.

Não lê nem guarda texto visível, descrições de conteúdo, imagens, campos de conta ou dados das notificações. Não executa cliques, gestos, navegação ou outras ações. Guarda localmente apenas a última estrutura, limitada a 100 nós e cerca de 5,8 KB. A estrutura pode ser apagada na própria aplicação e a autorização pode ser revogada nas definições Android.

A permissão de acessibilidade é tecnicamente poderosa e deve ser concedida apenas se o utilizador aceitar este diagnóstico. O filtro de pacote e as limitações descritas são controlos implementados pela aplicação, não uma garantia fornecida pelo Android.

## Tratamento dos dados
Na versão de código aqui revista:
- O manifesto não declara a permissão Android `INTERNET`.
- Não foi identificada uma implementação de envio de dados para um servidor no código da aplicação.
- O texto, título e corpo das notificações não são persistidos.
- Para correlação, são guardados localmente apenas o segundo do evento (epoch seconds) e dois indicadores de tipo (movimento/pessoa), num máximo de 200 eventos e com retenção de sete dias.
- Não são recolhidos Device ID, endereço MAC, credenciais ou palavras-passe.
- O `PendingIntent` original da MERCUSYS é reutilizado quando existe.
- O diagnóstico de acessibilidade não guarda texto da interface nem imagens; guarda somente estrutura técnica, localmente.

## Permissões e componentes
- `POST_NOTIFICATIONS`: necessária no Android 13 ou posterior para apresentar notificações próprias.
- `BIND_NOTIFICATION_LISTENER_SERVICE`: requisito de proteção do serviço de notificações.
- `BIND_ACCESSIBILITY_SERVICE`: requisito de proteção do diagnóstico opcional de interface; o utilizador tem de o ativar separadamente nas definições de acessibilidade.
- A atividade principal é exportada para poder ser aberta pelo launcher.
- Ambos os serviços são protegidos pelas permissões de ligação correspondentes do Android.

## Google Play Protect e distribuição
A assinatura APK válida, por si só, não elimina os avisos ou bloqueios do Play Protect relativos a permissões sensíveis. A nova permissão opcional de acessibilidade aumenta a sensibilidade da aplicação e pode tornar a instalação ou utilização mais difícil. Não se deve desativar o Play Protect nem contornar avisos do sistema.

## Limitações e estado de validação
A versão 0.5.0 é apenas uma sonda diagnóstica:
- Ainda não descarrega gravações da microSD.
- Não clica nem automatiza a interface MERCUSYS.
- O diagnóstico destina-se a identificar IDs e posições dos controlos relevantes, sem recolher o texto apresentado.
- A inspeção do código não equivale a auditoria independente ou certificação de segurança.
- A compilação e os testes no Pixel são necessários antes de considerar esta versão validada.
