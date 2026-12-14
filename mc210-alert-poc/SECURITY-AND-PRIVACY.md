# MC210 Alert — segurança e privacidade

## Finalidade
A MC210 Alert é uma aplicação auxiliar que identifica notificações de deteção emitidas pela aplicação MERCUSYS e apresenta uma notificação própria, reutilizando, quando disponível, a ação original da notificação.

## Acesso às notificações
O Android exige a autorização especial de acesso às notificações para que a aplicação possa observar notificações publicadas por outras aplicações. Este acesso é tecnicamente amplo: o serviço do Android pode receber notificações de várias aplicações.

O código desta versão aplica imediatamente um filtro ao pacote de origem e só continua a processar notificações de `com.mercusys.halo`. Para essas notificações, lê o título e o texto para reconhecer eventos de pessoa ou movimento. Não lê notificações de outras aplicações para qualquer finalidade funcional.

## Tratamento dos dados
- O código desta versão não declara a permissão Android `INTERNET`.
- Não inclui um serviço de envio de dados para um servidor.
- Não guarda o conteúdo das notificações em ficheiros ou numa base de dados.
- Não recolhe Device ID, endereço MAC, credenciais ou palavras-passe.
- O título/texto do alerta é usado em memória para construir a notificação espelhada.

A ação original da notificação MERCUSYS é reutilizada como `PendingIntent`, quando fornecida pela aplicação de origem. Ao tocar no alerta espelhado, o Android encaminha a ação para o destino definido pela MERCUSYS.

## Limitações
Esta versão é experimental. Ainda não descarrega gravações da microSD, não garante que a ação original abra o evento correto e não foi validada em todos os dispositivos/versões Android.

## Verificação
A descrição acima refere-se ao código-fonte desta versão. Não constitui auditoria independente, certificação de segurança, nem aprovação do Google Play Protect.
