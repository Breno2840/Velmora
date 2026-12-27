## Em desenvolvimento — Redesign visual baseado na referência premium

- Reconstruída a tela inicial com fundo preto profundo, identidade tipográfica serifada, cabeçalho compacto e abas de categoria no topo.
- Substituída a grade pequena de capas por uma estante horizontal com capas maiores, títulos legíveis e progresso individual visível.
- Redesenhado o cartão de retomada com capa ampliada e indicador de progresso proporcional à leitura.
- O leitor EPUB agora usa uma superfície em tom de papel, tipografia serifada, margens mais generosas e controles discretos na mesma paleta quente.
- Adicionada uma barra de progresso integrada ao rodapé do leitor EPUB para avançar diretamente entre páginas.
- Mantidos os arquivos locais, o progresso salvo, a importação e os modos alternativos de biblioteca.

## Em desenvolvimento — Paginação EPUB e compatibilidade de arquivos
- O leitor EPUB passou a reorganizar cada capítulo em colunas horizontais de largura fixa, sem rolagem vertical durante a leitura.
- As páginas do capítulo são renderizadas em snapshots locais e entregues ao motor OpenGL de virada de folha já utilizado pelo leitor de imagens.
- A posição da página dentro do capítulo é salva separadamente; o progresso geral continua registrando o capítulo.
- A paginação é refeita ao alterar fonte, espaçamento, tema ou orientação/tamanho da área de leitura; os controles deslizantes só disparam a renderização ao serem soltos para evitar trabalho repetido.
- A varredura agora registra motivos de falha por arquivo e apresenta detalhes de até oito itens que não puderam ser indexados.
- A identificação de arquivos compactados passou a verificar a assinatura ZIP, permitindo reconhecer arquivos ZIP nomeados incorretamente com extensão CBR/RAR na varredura, leitura e importação manual.
- A dependência Junrar 8.1.2 já declara suporte a RAR até a versão 7; a importação do Velmora ainda não solicita senhas, portanto arquivos protegidos continuam sem importação automática. Os motivos retornados pela biblioteca são apresentados no diagnóstico.

## Em desenvolvimento — Biblioteca premium e descoberta de arquivos
- Adicionado um terceiro modo de biblioteca, em lista editorial, com capa à esquerda, metadados e progresso à direita; os modos de capas e lombadas continuam disponíveis.
- A varredura automática agora contabiliza EPUBs e arquivos compactados reconhecidos pela extensão, mas que não puderam ser indexados, em vez de ignorá-los silenciosamente.
- A tela inicial informa quando arquivos EPUB/CBR/CBZ/RAR/ZIP foram encontrados, mas precisam ser importados manualmente.
- Mantidos os arquivos originais, o armazenamento local e os leitores existentes.

## 0.1.0-beta47 — Redesign da biblioteca e configurações
- Substituído o menu de configurações em popup por uma tela própria, com opções visuais claras e preferências persistentes.
- Reorganizada a página inicial com hierarquia editorial e retomada de leitura somente quando existe progresso.
- Mantidos os dois modos de estante e a tela Sobre com créditos e licenças.

## 0.1.0-beta46 — Estantes personalizáveis e tela Sobre
- Adicionadas duas apresentações da biblioteca: livros pela lombada e capas de frente, selecionáveis nas configurações.
- Criada uma estante com lombadas desenhadas nativamente, volumes, sombreamento e prateleira; o modo de capas mantém as capas reais das publicações.
- Adicionada animação de destaque e abertura ao tocar em um livro, com opção para ativar ou desativar.
- Criada a tela Sobre com versão, créditos, bibliotecas de terceiros e visualização local dos textos completos das licenças Apache 2.0, UnRAR e MIT.
- Mantida a leitura offline e o acesso aos arquivos em suas localizações originais.

## Virada 3D — correção do gesto ao soltar a folha
- Incorporado ao app o código Apache-2.0 do motor de virada 3D, com ajuste no tratamento de `ACTION_UP`/`ACTION_CANCEL`.
- O detector de gestos agora processa a posição final e o possível movimento rápido antes de iniciar a animação de conclusão/retorno, evitando que o evento de soltura sobrescreva o estado da dobra.
- Mantida a compatibilidade com Android 6.0 (minSdk 23); licença do componente incluída nos assets.

## Interface da biblioteca — nova composição nativa
- Removido o cabeçalho promocional e a organização em blocos que faziam a tela inicial parecer uma página web.
- Reorganizada a tela como biblioteca Android: barra superior compacta, acesso direto para adicionar publicações, retomada de leitura, estante horizontal e navegação inferior.
- Simplificados os cartões e removidos textos decorativos repetitivos, mantendo capas, progresso, importação, busca no aparelho e detalhes da origem dos arquivos.


## Ajustes de experiência — interface e virada de página
- Reorganização da página inicial com destaque para retomada de leitura, ações principais e coleção em hierarquia visual diferente.
- Leitor: refinamento da malha de dobra, redução do sombreado escuro e aumento da duração das animações automáticas para uma virada mais suave.
- Pré-carregamento de páginas adjacentes ampliado para reduzir solicitações de textura durante a dobra; cache de páginas aumentado de forma controlada.

## Em desenvolvimento — Acabamento do leitor imersivo

- Transformadas as barras do leitor em painéis flutuantes com margens laterais, superfícies grafite suaves e contornos discretos.
- Reorganizados visualmente voltar, título, contador e configurações, com áreas de toque mais claras.
- Refinados os controles inferiores para combinar com a nova identidade visual da biblioteca, mantendo a página como foco.

## Em desenvolvimento — Reformulação visual da biblioteca

- Reformulada a tela inicial com identidade visual mais coesa, hierarquia tipográfica e espaçamento mais confortável.
- Criado um destaque principal para as ações de adicionar publicações e localizar arquivos no dispositivo.
- Reorganizada a biblioteca com capas maiores, cartões mais leves e informações de progresso mais claras.
- Atualizada a navegação inferior para levar ao início, à biblioteca e aos ajustes.
- Preservados o armazenamento offline, a leitura direta dos arquivos, a importação, o progresso e os detalhes de origem.

## Em desenvolvimento — Virada de página 3D com OpenGL

- Substituído o efeito de compressão/sombra simulado por um renderizador de page curl baseado em OpenGL ES.
- A página agora é deformada por uma malha 3D, com frente e verso, curvatura e sombras durante o arraste.
- O gesto de virar é controlado diretamente pelo dedo; ao soltar, a folha conclui ou desfaz a virada.
- Integrado o provedor de páginas à biblioteca local, com pré-carregamento de páginas próximas e cache de memória limitado.
- Mantidos os modos LTR/RTL, o progresso por publicação, a navegação direta e os controles do leitor.
- Dependência licenciada sob Apache 2.0, compatível com o minSdk 23 atual.


- Adicionado gesto de segurar um dos cantos da página e arrastar lentamente para acompanhar a dobra em tempo real.
- A folha agora responde ao deslocamento horizontal e ao levantamento vertical do dedo, com malha mais densa e sombra variável.
- Ao soltar, a virada termina suavemente quando já avançou o suficiente; caso contrário, a página retorna.
- Aumentada a duração da transição automática para reduzir a sensação de troca instantânea.
- Mantidos os gestos de deslizar e os controles anterior/próxima.

## Em desenvolvimento — Efeito de virada de página

- Criado um renderizador de virada com malha de imagem, curvatura, compressão em perspectiva e sombra dinâmica.
- A animação é aplicada à navegação por deslize e aos controles de página anterior/próxima, respeitando a direção LTR/RTL.
- A próxima página é preparada em segundo plano antes da animação para reduzir bloqueios durante a leitura.
- A transição usa duração curta e aceleração suave; a página continua sendo exibida com ajuste à tela.
## Ajuste em desenvolvimento — Filtro de documentos do WhatsApp

- A varredura automática agora ignora a pasta `WhatsApp Documents` (incluindo subpastas como `Sent`), evitando que ZIPs de documentos recebidos/enviados sejam classificados como mangás apenas por conterem imagens.
- A exclusão é aplicada pelo caminho da pasta, sem impedir a descoberta de quadrinhos em outras pastas do armazenamento.

# Velmora — Histórico e acompanhamento

## Ajuste em desenvolvimento — Detalhes da origem dos arquivos

- Os itens encontrados pela biblioteca automática agora exibem a indicação “arquivo local”.
- Ao manter pressionada uma capa, o app mostra nome, extensão, quantidade de páginas e caminho completo do arquivo. Isso permite identificar arquivos inesperados antes de ajustar os critérios de busca.

Este arquivo é o registro principal das versões, decisões e testes do projeto. Atualizar este documento a cada mudança relevante para manter o desenvolvimento organizado.

## Visão do projeto

O Velmora será uma biblioteca digital universal, não limitada a mangás.

- **Mangás:** CBR, CBZ, RAR, ZIP e imagens.
- **HQs e quadrinhos:** leitura com direção ocidental (esquerda para direita).
- **Livros digitais:** EPUB e PDF.
- **Revistas e artbooks:** documentos e publicações baseadas em páginas.
- **Biblioteca unificada:** uma coleção organizada, com capas e progresso de leitura.
- **Offline-first:** arquivos locais, sem depender de servidores.

Os formatos serão adicionados gradualmente, mantendo a base atual funcional. A beta inicial prioriza importação, ordenação, leitura e salvamento do progresso.

## Estado atual

- Versão publicada: `0.1.0-beta10` (correção do verificador de atualizações em preparação para a beta11).
- Plataforma: Android nativo (Kotlin).
- `minSdk`: 23.
- Importação implementada: EPUB (leitor inicial), CBZ, ZIP, CBR, RAR e imagens JPG/JPEG/PNG/WebP/BMP.
- Leitor atual: páginas de imagem, painel de configurações, navegação LTR/RTL, opções de exibição e progresso salvo.
- **Última compilação:** GitHub Actions concluído com sucesso para a correção de RAR grande.
- **Artefato gerado:** `velmora-debug` — workflow run `51457455788`.
- **Teste pendente:** repetir a importação do RAR de aproximadamente 600 MB em um aparelho real. A compilação bem-sucedida não substitui esse teste.

## Histórico de versões

### Em desenvolvimento — Biblioteca indexada sem duplicação

- Adicionada a varredura do armazenamento compartilhado para localizar CBZ, CBR, ZIP e RAR sem copiá-los para o espaço privado do aplicativo.
- A biblioteca registra a origem e a lista de páginas internas; a leitura extrai uma página por vez para cache temporário.
- A busca inclui armazenamento interno e volumes removíveis acessíveis, ignora diretórios privados de outros aplicativos e evita cadastrar novamente a mesma origem.
- No Android 11 ou superior, a varredura completa depende da autorização especial de acesso a todos os arquivos concedida pelo usuário nas configurações do sistema.
- A indexação direta de EPUB/PDF e o agrupamento automático de imagens soltas permanecem como etapas seguintes; EPUBs já importados continuam preservados.

## Histórico de versões

### 0.1.0-beta11 — Correção do atualizador de betas

- O verificador consulta a lista de Releases do GitHub, incluindo pré-lançamentos.
- Releases beta com tags inválidas ou sem APK são ignoradas, evitando que uma publicação antiga interrompa a busca.
- Erros de consulta continuam sendo apresentados como falha de verificação, em vez de afirmar incorretamente que o app está atualizado.

### 0.1.0-beta10 — Publicação automatizada

- Corrigida a numeração automática das versões beta e publicada a primeira Release assinada pela automação.


### 0.1.0-beta09 — Ajuste da área segura da interface

- Corrigido o posicionamento da navegação inferior para respeitar a área ocupada pelos botões/gestos de navegação do Android.
- A barra inferior agora se mantém acima da navegação do sistema, com o fundo estendido de forma consistente até a borda inferior.
- Aplicado tratamento das barras do sistema na tela principal para evitar que conteúdo e opções fiquem encobertos.


### 0.1.0-beta08 — Navegação direta entre páginas

- Adicionados comandos para ir diretamente à primeira e à última página da sequência de leitura.
- Adicionada barra de progresso deslizante para saltar para qualquer posição sem avançar página por página.
- O contador de páginas agora pode ser tocado para abrir a opção "Ir para página" e digitar o número desejado.
- A navegação direta respeita a direção LTR/RTL e apresenta a posição na sequência de leitura, não apenas o índice físico do arquivo.
- Controles compactos e setas adaptadas à direção escolhida.

### 0.1.0-beta07 — Atualizações pelo próprio aplicativo

- Preparada assinatura permanente para builds de distribuição usando os quatro secrets do GitHub Actions; os valores não são armazenados no código.
- Criado workflow separado para gerar APK release assinado e publicar automaticamente em GitHub Releases ao enviar uma tag `v*`.
- Adicionada verificação automática de novas versões ao abrir o aplicativo e opção manual em Ajustes.
- Adicionado download com indicador de progresso e abertura do instalador Android usando FileProvider.
- A instalação continua exigindo confirmação do Android; o app não tenta instalar silenciosamente.
- A versão de distribuição usa versionCode 7 e versionName 0.1.0-beta07.

### 0.1.0-beta06 — Configurações premium do leitor

- Adicionado painel de configurações acessível durante a leitura, sem sair da publicação.
- Direção de leitura por publicação: esquerda para direita (LTR) ou direita para esquerda (RTL).
- No modo RTL, a leitura começa pela última imagem quando ainda não existe progresso salvo e segue em direção à primeira; no modo LTR, começa pela primeira e avança.
- Gestos de deslizar e toques nas laterais respeitam a direção escolhida.
- Adicionadas opções para ajustar a página à tela ou exibi-la em tamanho original.
- Adicionadas opções para ativar/desativar navegação por toque, navegação por gesto e indicador de página.
- Opção para manter a tela ligada durante a leitura.
- Preferências do leitor salvas individualmente por publicação.
- Progresso agora distingue uma publicação ainda não iniciada de uma publicação já aberta, mantendo compatibilidade com os dados anteriores.
- Biblioteca diferencia títulos ainda não iniciados daqueles com progresso salvo.

### 0.1.0-beta05 — Progresso de importação e prevenção de duplicados

- Adicionado indicador visual contínuo durante a importação, com mensagens por etapa e contagem de páginas encontradas.
- O botão de importação fica desativado enquanto uma operação está em andamento.
- Calculado um hash SHA-256 do conteúdo das páginas já extraídas e ordenadas.
- Antes de salvar na biblioteca, o Velmora compara o hash com os itens existentes e impede a inclusão de conteúdo idêntico, mesmo que o arquivo tenha sido renomeado.
- Quando encontra uma duplicata, informa o título que já está na biblioteca e descarta os arquivos temporários.
- Metadados antigos continuam compatíveis; itens importados antes desta versão ainda não possuem hash salvo e não podem ser reconhecidos retroativamente sem reprocessamento.


### 0.1.0-beta04 — Estabilidade na importação de RAR grande

- Evitada a abertura de RAR por `InputStream` no Junrar, que pode manter o arquivo compactado em memória.
- O RAR agora é copiado em blocos para um arquivo temporário no armazenamento privado e aberto por acesso a arquivo.
- Limite do arquivo compactado aumentado para 1 GB.
- Limite do conteúdo extraído aumentado para 1 GB.
- Mantido o limite de 40 MB por imagem e o máximo de 2.000 páginas.
- Arquivo RAR temporário removido após a extração ou em caso de falha.
- Compilação Android validada pelo GitHub Actions; teste físico ainda pendente.

### 0.1.0-beta03 — Suporte a CBR/RAR

- Adicionada extração de arquivos CBR e RAR com Junrar.
- Mantida a importação de CBZ/ZIP e imagens.
- Atualizadas as mensagens da biblioteca e a documentação para listar os formatos.

### 0.1.0-beta02 — Fundação do leitor

- Importação de CBZ/ZIP pelo Android Storage Access Framework.
- Importação de múltiplas imagens JPG, JPEG, PNG, WebP e BMP.
- Ordenação natural das páginas e validação dos arquivos de imagem.
- Armazenamento privado das páginas importadas e metadados persistentes da biblioteca.
- Leitor em tela cheia com deslize, toque nas laterais e controles anterior/próxima.
- Salvamento automático da posição de leitura.
- Redimensionamento de imagens na decodificação e limites de segurança na importação.

## Próximas etapas

1. Testar a varredura automática e a leitura direta de CBZ/CBR/RAR/ZIP grandes, confirmando que os arquivos originais não são duplicados.
2. Importar o mesmo arquivo novamente (inclusive renomeado) e confirmar que o Velmora avisa sobre a duplicata sem criar outro item.
3. Verificar ordem das páginas, abertura do título e persistência do progresso após fechar e reabrir o Velmora.
4. Melhorar a biblioteca: capas reais, estante/carrossel e identificação do tipo de publicação.
5. Preparar a arquitetura universal de publicações antes de adicionar EPUB e PDF.
6. Adicionar agrupamento por pastas e capítulos.
7. Refinar visualmente o painel de leitura, validar os comportamentos RTL/LTR em aparelhos reais e, posteriormente, avaliar o efeito de virada de página 3D.

## Limites e observações da beta

- O limite atual de importação RAR é 1 GB para o arquivo compactado e 1 GB para o conteúdo extraído; cada imagem pode ter até 40 MB.
- A importação manual antiga ainda copia arquivos para o armazenamento privado. Os itens encontrados pela biblioteca automática mantêm a origem e usam cache temporário por página.
- Arquivos RAR protegidos por senha ainda não são suportados.
- Os limites e o comportamento com arquivos grandes precisam ser confirmados em aparelhos reais.
- PDF, capas reais e agrupamento avançado ainda não estão implementados. O suporte EPUB inicial inclui importação offline, navegação por capítulos, ajuste de texto, temas claro/sépia/escuro e progresso por capítulo.

## Em desenvolvimento — Limites da virada 3D
- Limitada a superfície OpenGL à área efetivamente ocupada pela página, respeitando a proporção original e o modo de ajuste selecionado.
- Impedido que a folha dobrada ultrapasse a página e invada as barras do leitor.

## Em desenvolvimento — Refinamento da virada 3D
- Aumentada a subdivisão da malha para uma curvatura visual mais contínua.
- Suavizada a sombra interna e ajustada a iluminação junto à dobra.
- Definida a cor neutra das faces da folha para evitar tonalização indesejada.
- Separados os cliques de navegação dos gestos de arraste; toques durante uma virada em andamento são ignorados.
- Reduzida a tolerância de movimento para distinguir melhor um toque de um arraste intencional.

## Em desenvolvimento — Ajuste automático de página
- A preferência de escala foi atualizada para que instalações existentes iniciem em Ajustar à tela, evitando páginas exibidas no tamanho nativo reduzido.
- A opção Tamanho original continua disponível nas configurações do leitor.

## Em desenvolvimento — Navegação e interface de leitura
- Removida a virada de página por toque nas laterais; toques simples apenas mostram ou ocultam os controles.
- A virada de página fica reservada ao arraste da folha e aos comandos explícitos anterior/próxima.
- Removida a opção de toque lateral das configurações para evitar conflito com o gesto de page curl.
- Refinadas as barras superior e inferior com superfícies escuras translúcidas, cantos arredondados voltados para a página, elevação e controles mais legíveis.
- Melhorado o truncamento do título para não comprimir o contador e as configurações.

## Em desenvolvimento — Correção de flash durante a virada
- Removida a imagem de reserva da composição assim que o renderizador OpenGL termina a preparação inicial.
- Liberada a referência visual da ImageView antiga para impedir que a página anterior apareça por trás da superfície de textura durante a atualização das páginas.
- Mantido o bitmap inicial apenas como referência para cálculo do tamanho da página.


## 0.1.0-beta49 — Refinamento dos controles de leitura

- Corrigida a referência de contexto ao abrir as configurações da biblioteca, que impedia a compilação.
- Reorganizados os comandos do leitor com ícones distintos para primeira página, anterior, próxima e última página.
- Reestruturadas as configurações de leitura em grupos visuais separados, com opções de direção, ajuste da página e comportamento.
- Melhorado o contraste e o acabamento do painel de configurações do leitor.


## 0.1.0-beta50 — Nova direção visual da biblioteca e do leitor

- Iniciada uma reformulação real da composição da biblioteca: apresentação editorial, hierarquia de texto mais clara e menos elementos decorativos artificiais.
- Removida a moldura de madeira simulada que competia com as capas; a coleção passa a ter mais respiro e alinhamento consistente.
- Padronizadas as capas frontais, removidas inclinações aleatórias e refinados tamanhos, recortes e espaçamentos.
- Reduzido o peso visual dos controles inferiores do leitor: navegação anterior/próxima em botões compactos e barra de posição mais discreta.
- Preservados os arquivos originais, a indexação local, os formatos e o progresso de leitura.
- Esta etapa é uma primeira entrega visual; a validação final depende da inspeção no aparelho e de ajustes após o teste.


## 0.1.0-beta51 — Reconstrução da biblioteca

- Substituída a composição anterior da tela inicial por uma biblioteca em grade de duas colunas, com cartões individuais e capas maiores.
- Criado um bloco de retomada de leitura independente, com capa, título e posição.
- Refeito o estado vazio com ação direta para adicionar a primeira publicação.
- Reorganizados cabeçalho, identidade do aplicativo e navegação inferior.
- Preservado o modo de lombadas em uma lista vertical própria.
- Mantidos os formatos, importação, leitura offline, progresso e arquivos originais.
