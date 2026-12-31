# Lume • Controle Wi-Fi e infravermelho para projetor

Use o celular como controle remoto do **AC1041-X7**. Em celulares Android com emissor infravermelho compatível, você também pode ligar o projetor em espera. As setas, o mouse, o touchpad e os demais controles funcionam por Wi-Fi, inclusive em celulares sem infravermelho.

[**Baixar o receptor para o projetor**](https://github.com/diegooliveiraweb/lume-projetor/releases/latest/download/Lume-Projetor-AC1041-X7.apk) · [**Baixar o app para Android**](https://github.com/diegooliveiraweb/lume-projetor/releases/latest/download/Lume-Android.apk) · [Versões e verificações SHA-256](https://github.com/diegooliveiraweb/lume-projetor/releases)

<p align="center">
  <img src="docs/setas.png" width="30%" alt="Modo Setas com OK no centro">
  <img src="docs/mouse.png" width="30%" alt="Modo Mouse com botão de clique">
  <img src="docs/touchpad.png" width="30%" alt="Touchpad com área de gestos">
</p>

## Imagem mais clara

Atualize **o receptor e o controle para a versão 1.9.0**. Se usa o navegador, atualize o receptor e recarregue a página. Abra um vídeo e toque em **Imagem mais clara**, abaixo dos botões de foco e RAM. Aguarde alguns segundos até o seletor ficar amarelo. Para comparar, toque de novo na mesma cena.

O Lume usa o processamento de imagem do AC1041-X7 com firmware `KSD.FJ350.ZX.PT.240509`. Ele aumenta o brilho em até 10 pontos e reduz o contraste em até 5 pontos. No aparelho testado, brilho e contraste passaram de 55 e 55 para 65 e 50. Isso pode tornar cenas escuras mais visíveis, com pretos menos profundos. O resultado varia por fonte e conteúdo. A potência do LED e os lúmens físicos permanecem iguais.

O receptor guarda os valores originais por entrada e modo de imagem. Desative na mesma entrada e no mesmo modo para restaurá-los. Se mudar um valor manualmente, o Lume preserva essa mudança. Desative antes de limpar os dados ou remover o receptor. O celular só confirma a mudança após a leitura do projetor. Outros controles pareados recebem o estado na próxima sincronização.

## Instalar um APK do celular no projetor

Atualize **o receptor do projetor e o app do celular para a versão 1.8.0 ou posterior** pelos links acima. Quem já tem o kit pode atualizar os dois APKs por cima das versões anteriores e abrir o Lume no projetor. Se usa o navegador, basta atualizar o receptor e recarregar a página.

1. Conecte os aparelhos à mesma rede privada e pareie o controle. Toque em **APK** no topo ou em **Preferências → Instalar APK no projetor**.
2. Toque em **Escolher APK**. Se o arquivo não aparecer em Recentes, procure em **Downloads**. Confira o IP, o nome e o tamanho antes de tocar em **Enviar ao projetor**.
3. Mantenha o Lume aberto até o fim do envio. O controle volta ao modo **Setas**. Confira o nome do app na projeção, pressione **↓** e **→** até destacar **Instalar** e toque em **OK**. Se preferir, selecione **Cancelar**. O celular mostra o resultado.

<img src="docs/apk.png" width="280" alt="Seleção de um APK de exemplo no Lume">

Envie um único arquivo `.apk` assinado e independente, de até **512 MB**, compatível com Android 9 e ARM de 32 bits (armeabi-v7a ou universal). Pacotes divididos, XAPK, APKS e AAB não são aceitos. O projetor precisa de espaço para receber e instalar o app. O Lume reserva uma margem de 64 MB antes do envio.

O receptor usa o instalador do Android. Se o sistema solicitar permissão para instalar apps dessa fonte, confira se a origem é **Lume • Controle Wi-Fi**. Envie apenas APKs confiáveis. O arquivo passa diretamente pela rede local, via HTTP sem criptografia. Qualquer controle pareado pode solicitar uma instalação e navegar na tela de confirmação.

## Ligar por infravermelho

O **Lume Android 1.7.0** usa o emissor integrado de celulares Android 8 ou posteriores que oferecem a API [ConsumerIrManager](https://developer.android.com/reference/android/hardware/ConsumerIrManager) a 38 kHz. O projetor precisa estar na tomada e em espera. Para ligar por infravermelho, você pode usar o app sem Wi-Fi, sem IP e sem pareamento.

1. Na primeira abertura, toque em **Ligar por IR** na janela do IP. Se já informou o IP, procure **Ligar por infravermelho** no pareamento ou nas preferências. Em um celular pareado, o botão de energia fica **verde** quando o receptor deixa de responder.
2. Aponte o emissor para o sensor do projetor, escolha **Código 1** e toque em **Ligar**. Se ele não responder, aguarde e tente os outros códigos, um por vez. O app memoriza o último código enviado.
3. Assim que o receptor responder pelo Wi-Fi, o botão volta a ficar **vermelho** e abre o menu de desligamento. Falta de conexão também pode indicar um problema de rede. Confira se o projetor está em espera antes de enviar o sinal.

A função aparece apenas no APK para celulares compatíveis. O navegador e os celulares sem emissor continuam usando Wi-Fi. O sinal de energia é o mesmo do controle físico e pode abrir o menu de desligamento se o projetor já estiver ligado.

Os quatro códigos vêm das entradas `KEY_POWER` de `/atv/etc/key.xml` no AC1041-X7 com firmware KSD.FJ350.ZX.PT.240509. O teste em `tests/NecTest.java` confere a sequência de pulsos e a ordem dos bits. A transmissão com um celular equipado com emissor e a resposta do projetor em espera ainda precisam de validação física.

## Arrastar no Touchpad

Com o controle e o receptor **1.6.0** ou posteriores, posicione o ponteiro sobre o vídeo. Dê dois toques rápidos no mesmo lugar do Touchpad e mantenha o dedo na tela no segundo toque. Deslize para cima para passar ao próximo vídeo e levante o dedo para soltar. O gesto funciona em qualquer direção nos aplicativos que aceitam arrastar com o mouse.

O Touchpad indica **Arrastando** enquanto o botão está pressionado. O primeiro toque aguarda uma fração de segundo para evitar pausar o vídeo. Um toque simples continua clicando, um dedo move o ponteiro e dois dedos rolam a página. Se o Wi-Fi cair, o projetor solta o botão automaticamente.

## Limpar RAM do projetor

Com o receptor e o app Android na versão **1.5.0** ou posterior, toque em **Limpar RAM** ao lado do foco. O botão funciona nos modos Setas, Mouse e Touchpad. Se usa o navegador, recarregue a página depois de atualizar o receptor.

O Lume pede ao Android do projetor que encerre os processos em segundo plano dos apps instalados pelo usuário. O aplicativo em uso, o launcher, o teclado ativo, o controle Wi-Fi e os componentes do sistema continuam funcionando. O Android pode manter serviços ativos ou reiniciar processos quando necessário.

O botão mostra por alguns segundos a **memória disponível após a limpeza**. Esse valor inclui a memória que já estava livre. A ação não apaga dados, não remove os apps dos recentes e não afeta a RAM do celular.

## OK prolongado

No modo **Setas**, toque em **OK** para selecionar ou segure para abrir as opções nos aplicativos compatíveis. No Lume Home, segure **OK** sobre um favorito para mover ou remover o atalho. Soltar o botão depois do gesto não envia outro clique. No modo **Mouse**, o botão central continua sendo um clique do mouse.

Atualize o receptor e o app Android para a versão **1.4.1** ou posterior. No navegador, recarregue a página depois de atualizar o receptor.

## Desligar o projetor

Na versão **1.4.0**, toque no **ícone vermelho de energia** no canto superior direito. O Lume abre o menu original de energia do AC1041-X7 na projeção e muda o controle para **Setas**.

**Atenção à contagem regressiva.** No firmware testado, o projetor pode desligar sozinho após cerca de 13 segundos. Para cancelar, toque em **Voltar** antes de a contagem terminar. Para confirmar, selecione **Desligar** na projeção e pressione **OK**.

O botão não repete ao ser segurado. Para voltar a ligar, use o controle físico ou o recurso de infravermelho em um celular compatível.

## Atalho de Bluetooth

Na tela principal, toque no **símbolo do Bluetooth** entre APK e as preferências para abrir as configurações de Bluetooth do projetor. Use as setas e **OK** para navegar pelos dispositivos. O atalho não altera os pareamentos.

O atalho e o envio automático de Enter exigem a versão **1.3.0** ou posterior no projetor e no celular. Se usa o navegador, atualize o receptor e recarregue a página.

## Vibração ao tocar

A partir da versão **1.3.1**, cada toque em um botão do controle dá uma vibração curta. Segure um botão para repetir o comando com uma única vibração no início. No touchpad, o clique vibra e o gesto de deslizar é silencioso.

O app Android respeita as configurações de resposta tátil do celular. No navegador, a vibração depende do suporte do aparelho e do navegador.

## Foco e ponteiro

A partir da versão **1.2.0**, atualize o receptor no projetor e o aplicativo no celular. Para usar no navegador, atualize o receptor e recarregue a página.

- **Foco − e +** ficam abaixo do volume nos três modos. Toque para dar um passo ou segure para repetir. Cada pulso termina no próprio projetor, mesmo se o Wi-Fi cair.
- **Mouse** e **Touchpad** mostram o ponteiro. Toque em **Setas** para ocultá-lo e voltar a navegar nos menus. Se o mouse virtual do controle físico estiver ligado, selecionar **Setas** também o desativa.
- Se tiver usado outro controle, toque novamente na aba desejada para sincronizar o modo.

Os comandos de foco e a visibilidade do ponteiro dependem do firmware. Ambos foram testados no AC1041-X7 com Android 9.

## Digitar pelo celular

<img src="docs/teclado.png" width="285" alt="Tela de envio de texto e teclas de edição">

1. Atualize o receptor **e** o aplicativo Android para a versão 1.3.1 ou posterior. No navegador, recarregue a página depois de atualizar o receptor.
2. Selecione um campo de busca ou de edição na projeção. No celular, toque no ícone de **teclado** ao lado das preferências.
3. Use o teclado do celular para escrever ou colar até 256 caracteres por vez. Toque em **Enviar** ou use a tecla de envio do celular. O projetor recebe o texto e um Enter. Depois da confirmação, o celular volta à tela principal do controle no mesmo modo de navegação.
4. Se não houver confirmação, confira o campo na projeção antes de tentar de novo para evitar duplicar o envio.
5. **Apagar**, **Espaço** e **Enter** atuam diretamente no projetor. Se o aplicativo ignorar o Enter numérico, feche o painel com **×** e use **OK** ou selecione a lupa na projeção.

O texto com acentos e emojis usa temporariamente a área de transferência do projetor. A opção **Usar colagem para todo texto** também envia por colagem as frases sem acentos. Alguns apps usam teclados próprios e podem recusar colagem ou teclas externas. Evite digitar senhas e dados pessoais, pois o tráfego local não é criptografado.

Para experimentar sem fazer uma busca, abra **Lume → Testar teclado** no projetor. O campo é descartado ao fechar.

## Antes de instalar

| Dispositivo | Requisitos |
| --- | --- |
| Projetor | AC1041-X7 com Android 9 e firmware compatível com os dispositivos virtuais Hi keyboard e Hi mouse em ARM de 32 bits. |
| Celular | Android 8 ou posterior com WebView atualizado para usar o APK. Também é possível usar um navegador com JavaScript, sem instalar o APK no celular. |
| Rede | Os dois aparelhos devem conseguir se comunicar pela rede local. O projetor precisa estar ligado e ter um endereço IPv4 privado. |

A versão inicial foi testada em um AC1041-X7 com firmware KSD.FJ350.ZX.PT.240509. Outros firmwares podem restringir o acesso aos dispositivos de entrada. A comunicação por Wi-Fi exige o projetor ligado.

## Instalar e parear

1. **No projetor**, instale o arquivo `Lume-Projetor-AC1041-X7.apk`. Se preferir, copie o APK para um pendrive e abra o arquivo no gerenciador de arquivos do projetor. Confirme o nome do aplicativo antes de instalar.
2. Conecte o celular ao mesmo Wi-Fi do projetor. Abra **Lume • Controle Wi-Fi** no projetor. Se aparecer apenas o aviso “Lume ativo” logo depois de ligar, abra o aplicativo mais uma vez.
3. Escolha uma das opções abaixo. Mantenha a tela de pareamento aberta até o celular conectar.

### Opção A · Usar o navegador

Aponte a câmera do celular para o QR Code da projeção. Abra o link que aparecer. Se a câmera não reconhecer o código, digite no navegador o endereço completo exibido no projetor, incluindo `http://` e `:8742`, e informe os seis dígitos.

### Opção B · Instalar no Android

Instale `Lume-Android.apk` **no celular**. Na primeira abertura, informe apenas o IP exibido no projetor, sem `http://` e sem `:8742`. Depois digite os seis dígitos da projeção.

Quando o modelo aparecer com o indicador verde, toque em **Início** para voltar à tela inicial do projetor. O pareamento fica salvo. O navegador e o aplicativo guardam acessos separados.

## Usar o controle

| Modo | Como usar |
| --- | --- |
| **Setas** | Segure as setas para repetir. Toque em **OK** para selecionar ou segure para abrir opções. |
| **Mouse** | Toque nas setas para fazer pequenos ajustes. Segure uma direção para acelerar e toque no centro para clicar. |
| **Touchpad** | Mova com um dedo, toque para clicar ou role com dois dedos. Para arrastar, dê dois toques e deslize sem levantar o dedo no segundo. |

Voltar, Início, Menu, volume, mudo e reprodução ficam disponíveis nos três modos. A resposta de mídia e rolagem varia conforme o app aberto. O botão no canto superior direito permite ajustar a velocidade do ponteiro, abrir as configurações do projetor ou trocar o IP no Android.

### Iniciar com o projetor

O firmware testado pode impedir o início automático de aplicativos de terceiros. Se você usa o **Projectivy Launcher**, abra **Configurações de Projectivy → Energia → Iniciar automaticamente após ligar** e selecione **Lume • Controle Wi-Fi**. Isso substitui a seleção anterior nesse menu. Se preferir, abra o Lume manualmente depois de ligar o projetor.

## Privacidade e pareamento

- O Lume usa **HTTP local sem criptografia** na porta TCP 8742. Use apenas em rede privada de confiança. Não exponha essa porta à internet.
- O código de pareamento é de uso único e expira em três minutos. Não compartilhe imagens do código nem do QR. Depois de cinco tentativas incorretas, aguarde um minuto.
- Para revogar os acessos, abra **Desconectar todos os celulares** no projetor. **Esquecer pareamento** no celular apaga somente a credencial daquele cliente.
- O controle não precisa de depuração ADB durante o uso.

## Se algo não funcionar

| Sintoma | O que verificar |
| --- | --- |
| A tela mostra “Aguardando Wi-Fi” | Confira a conexão de rede e aguarde o projetor receber um endereço IPv4 privado. |
| Aparece “Falha ao iniciar o controle” | Confira o modelo e o firmware. O receptor precisa de acesso aos dois dispositivos de entrada compatíveis e da porta 8742 livre. |
| O celular está sem conexão | Confira o endereço atual no projetor. Use **Alterar IP do projetor** no Android ou abra o novo endereço no navegador. Redes de convidados podem isolar os aparelhos. |
| O código expirou | Abra o Lume no projetor e use o código atual. Cada novo cliente precisa de seu próprio pareamento. |
| O controle parou após reiniciar | Abra o Lume no projetor ou confira a opção de início automático do Projectivy. |

Para relatar um problema, [abra uma issue](https://github.com/diegooliveiraweb/lume-projetor/issues) com o modelo, a versão do firmware, o modo de controle e os passos para reproduzir. Oculte códigos, endereços de rede e identificadores pessoais.

## Compilar a partir do código

O projeto usa Java e ferramentas de linha de comando do Android SDK. O script foi preparado para Windows com PowerShell 7, JDK 21, Android SDK Platform 34, Build Tools 35.0.0 e `curl.exe`.

```powershell
git clone https://github.com/diegooliveiraweb/lume-projetor.git
Set-Location lume-projetor
./build.ps1
```

Se necessário, passe os diretórios com `-Sdk` e `-Jdk`. O script também reconhece `ANDROID_HOME` e `JAVA_HOME`. Na primeira execução, ele baixa o ZXing Core 3.5.3, verifica o SHA-256 e pede uma senha para criar uma chave de assinatura local em `.local/lume.jks`. Guarde a chave e a senha fora do Git. APKs assinados com outra chave não atualizam diretamente os APKs da versão publicada.

A pasta `build/` recebe os dois APKs e `SHA256SUMS.txt`. O APK do celular é compilado primeiro e incorporado ao receptor para download pela rede local.

| Caminho | Conteúdo |
| --- | --- |
| `src/` | Tela de pareamento, serviço de rede e comandos do projetor. |
| `phone/src/` | Aplicativo Android do celular e configuração do endereço. |
| `assets/index.html` | Interface compartilhada entre aplicativo e navegador. |
| `build.ps1` | Compilação, assinatura e verificação dos pacotes. |

O receptor utiliza [ZXing Core](https://github.com/zxing/zxing) para gerar QR Codes. A [licença Apache 2.0 do ZXing](docs/third-party/ZXing-Apache-2.0.txt) refere-se a essa dependência.
