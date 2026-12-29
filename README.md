# Pausa

App Android que limita qualquer app por sessões de uso, com um intervalo obrigatório entre elas.

1. Você escolhe os apps na lista. Todos começam desligados.
2. Ao fim do limite de uso (5 minutos por padrão), um pop-up cobre o app e começa a pausa (15 minutos por padrão).
3. Abrir o app durante a pausa mostra o tempo restante e o botão "Sair". Não há "mais 5 minutos".
4. Terminada a pausa, o app é liberado para uma nova sessão.

Sair antes do limite interrompe a contagem. Ficar fora por um tempo igual ou maior que o da pausa zera a contagem. Os tempos podem
ser mudados para todos os apps ou para um só.

A lista de apps mostra, em tempo real, o uso restante de cada app limitado e quanto falta para o limite se renovar ou para a pausa
terminar. Com algum app em pausa, um destaque no alto da tela mostra qual será liberado primeiro e em quanto tempo.

O tema claro ou escuro segue o do celular até o primeiro toque no botão de sol ou lua, no alto da tela principal. A partir daí,
vale a sua escolha, também no pop-up. Para voltar a seguir o celular, só apagando os dados do app, o que apaga também os limites.

Os dados ficam no aparelho. O app não tem contas, anúncios nem estatísticas e não pede acesso à internet.

## Requisitos

Android 12 ou mais recente. Testado num Redmi Note 11S com Android 13 e HyperOS 1; em outros aparelhos, ainda não.

## Instalação

1. Copie o `Pausa-v1.1.0.apk` para o celular e abra o arquivo.
2. Se o sistema pedir, permita instalar apps dessa origem. O Play Protect pode bloquear a instalação, por não conhecer o app; se
   for preciso desativá-lo, ligue-o de novo logo depois.
3. Abra o Pausa e siga a tela de permissões até aparecer "Tudo pronto. A proteção está ativa."
4. Ligue na lista os apps que quer limitar.

Se o Android disser que a acessibilidade é uma configuração restrita, abra as informações do app, permita as configurações
restritas (pode estar no menu de três pontos) e tente de novo. Isso ocorre com apps instalados por arquivo.

## Permissões

| Item | Para quê |
|---|---|
| Acessibilidade | saber qual app está aberto e mostrar o pop-up; o conteúdo das telas não é lido |
| Início automático (Xiaomi) | voltar sozinho se o sistema encerrar o Pausa |
| Cadeado nos recentes (Xiaomi) | não parar ao limpar os apps recentes |
| Bateria sem restrições | não ser encerrado em segundo plano |
| Telefone | sair da frente quando chega uma ligação; número e contato não são lidos |
| Notificações | avisar se a proteção parar |

## Limitações

- O Pausa ajuda a conter o impulso, mas não impede que o dono do aparelho o desinstale, force a parada ou retire permissões.
- Com o pop-up "Tempo esgotado" na tela, o som de mídia fica mudo, inclusive a música de outros apps, que pode não voltar sozinha.
  Fora do pop-up, som e vídeo em segundo plano ou em miniatura não são interrompidos nem contados.
- Espaços separados e apps duplicados do HyperOS não são cobertos.

## Compilação

É preciso ter o JDK 21 e o Android SDK 37.2, com `JAVA_HOME` e `ANDROID_HOME` definidos.

```bash
./gradlew :app:testDebugUnitTest   # testes
./gradlew :app:assembleDebug       # app/build/outputs/apk/debug/
./gradlew :app:assembleRelease     # app/build/outputs/apk/release/
```

A versão de entrega é assinada se houver um `keystore.properties` na raiz, que não vai para o git. Sem ele, o APK sai sem
assinatura e não pode ser instalado.

```properties
storeFile=/caminho/da/chave.jks
storePassword=...
keyAlias=...
keyPassword=...
```

Um APK assinado com outra chave não atualiza o app já instalado: é preciso desinstalar antes, o que apaga as configurações.

## Código

Kotlin e Jetpack Compose, num único módulo, em `app/src/main/kotlin/io/github/gabrielsarmento97/pausa/`:

- `dominio`: regras do ciclo em Kotlin puro, com testes
- `dados`: gravação, escolha de tema, lista de apps e relógio
- `protecao`: serviço de acessibilidade, pop-up, vigia e avisos
- `ui`: telas, tema e componentes visuais

## Fontes

O app inclui duas fontes, ambas sob a [SIL Open Font License 1.1](https://openfontlicense.org):

- [Archivo Black](https://github.com/Omnibus-Type/ArchivoBlack), de The Archivo Black Project Authors
- [Space Grotesk](https://github.com/floriankarsten/space-grotesk), de The Space Grotesk Project Authors

Os avisos de direitos autorais e as licenças completas estão em `app/src/main/assets/licencas/`.
