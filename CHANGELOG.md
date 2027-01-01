## 01/01/2027 — Maior confiabilidade na verificação de atualizações
- Adicionada consulta alternativa ao feed público de versões do GitHub quando a API REST estiver indisponível ou limitada.
- Mantida a consulta principal pela API, incluindo suporte às versões beta e download do APK publicado.
- Melhorado o diagnóstico quando as duas fontes de atualização falham.

## 01/01/2027 — Marcadores por página e controles reorganizados
- O marcador EPUB agora é associado à posição de leitura atual, em vez de marcar o capítulo inteiro.
- A fita visual acompanha a página atual e é atualizada ao navegar dentro do mesmo capítulo.
- O botão de marcador fica sozinho na pílula superior, ao lado do título do livro.
- Os controles de fonte (Aa) e tema (sol) foram movidos para a pílula inferior, junto ao indicador de progresso.

## 01/01/2027 — Legibilidade das configurações

- Aumentada a tipografia dos nomes, descrições e opções para melhorar a leitura.
- Reduzidas as margens laterais e ampliados os espaçamentos internos dos cartões, aproveitando melhor a largura disponível.
- Reforçada a separação visual entre as seções sem adicionar elementos desnecessários.

## 01/01/2027 — Painel de estatísticas e histórico diário

- Reformulada a tela “Sua jornada” com hierarquia visual mais clara e cartões de leitura.
- Adicionado gráfico de atividade dos últimos 7 dias, com tempo de leitura por dia e resumo de páginas.
- O acompanhamento diário passa a registrar tempo, páginas/capítulos e sessões, além de calcular dias ativos, média por dia ativo e sequência de leitura.
- Incluído um resumo do progresso da biblioteca, com percentual geral e progresso das publicações.
- Mantidos os totais e as conquistas existentes; o histórico diário começa a ser preenchido a partir desta versão, sem inventar dados retroativos.

## 30/12/2026 — Biblioteca sem cintilação
- Removida a animação de entrada em sequência ao abrir o app, evitando que todas as capas pisquem.
- A biblioteca agora preserva as linhas já exibidas e ignora atualizações quando a lista visível não mudou.

## 30/12/2026 — Menu da tela inicial
- Removida a opção duplicada “Ajustes” do menu de três pontos; as configurações continuam acessíveis pelo botão dedicado na navegação inferior.

## 30/12/2026 — Ajustes do leitor EPUB
- Restaurados os atalhos discretos Aa (fonte) e ☼ (aparência) na pílula superior.
- Pílulas do EPUB agora usam fundo opaco nos temas claro e sépia; o tema escuro mantém seu visual.
- Ajustado o zoom por pinça exclusivamente nos quadrinhos (CBR/CBZ), com limite de ampliação e atualização explícita da matriz de imagem.

## 30/12/2026 — Interface unificada dos leitores

- Padronizadas as barras flutuantes de EPUB e quadrinhos: título em pílula superior e progresso com posição da leitura na pílula inferior.
- Removidos os controles visuais redundantes do rodapé do EPUB; sumário, marcadores, aparência e tema continuam acessíveis pelo toque no título.
- Quadrinhos agora exibem posição e percentual no mesmo formato visual do EPUB; o número da página saiu da pílula superior.

## Leitor de quadrinhos — interface minimalista e zoom por gesto

- Removidos o botão de engrenagem, o botão de voltar e as setas de navegação da interface durante a leitura.
- O topo agora é uma única pílula flutuante com título e posição; tocar no contador permite ir diretamente a uma página.
- As configurações continuam acessíveis ao manter o título pressionado, sem adicionar ícones permanentes à tela.
- O rodapé foi reduzido a uma pílula fina com apenas a posição deslizável da leitura.
- Toques simples mostram ou ocultam os controles; deslizar horizontalmente continua avançando ou voltando páginas.
- Adicionado zoom por pinça com limite de 2,25× e arraste para percorrer a imagem ampliada. Não há botões de zoom.
- A imagem retorna ao enquadramento ajustado ao trocar de página, evitando manter um recorte inesperado.

## Correção do progresso da leitura e da sincronização da biblioteca

- EPUB agora grava a progressão global real informada pelo Readium a cada atualização do localizador, mantendo o capítulo separado para retomar a leitura no ponto correto.
- A porcentagem exibida na estante passa a refletir a posição dentro do capítulo, e não apenas a troca de capítulo.
- Atualizações de progresso e a mesclagem final da varredura agora usam o mesmo bloqueio de sincronização.
- A varredura mescla apenas publicações recém-descobertas à biblioteca mais recente, preservando progresso, favoritos e estado de leitura que tenham sido alterados enquanto ela estava em andamento.

- A estante agora recarrega o progresso salvo sempre que o usuário retorna de um leitor, sem depender da comparação com uma chave de renderização em cache.
## Ajustes visuais do leitor

- Indicador da busca automática agora é somente um ponto, sem fundo ou contorno oval.
- Leitor CBR alinhado ao EPUB: barras superior e inferior em pílulas centralizadas, largura contida e cantos mais arredondados; título com tipografia serifada.
- A apresentação detalhada do progresso de importação continua usando sua própria pílula.

## Melhorias na biblioteca

- Atualização do progresso de leitura revalidada após o retorno do leitor, aguardando a persistência final da posição do EPUB antes de comparar os dados da estante.

- Indicador da busca automática reduzido a um pequeno ponto discreto, sem texto ou cartão flutuante.
- Busca automática limitada a uma execução a cada cinco minutos durante o uso, mantendo a atualização manual disponível.
- Retorno à biblioteca não recria capas e linhas quando os dados não mudaram, evitando piscadas ao voltar de outra tela ou quando a busca termina.
- A lista só é reconstruída após a busca quando novos títulos forem encontrados.

## Em desenvolvimento — Leitor de quadrinhos sem page curl

- Removido temporariamente o renderizador de virada 3D/OpenGL do leitor CBR/CBZ.
- As páginas voltam a ser exibidas diretamente na ImageView, sem malha de dobra, texturas OpenGL ou sombras do efeito.
- Mantidos os gestos de deslize, toques laterais, navegação por botões, direção LTR/RTL, ajuste de página, progresso e indicador.
- Removida das configurações a opção de animação, pois a troca de página está temporariamente no modo normal/instantâneo.
- O leitor EPUB permanece com as transições animadas nativas do Readium; a versão 3.2.0 não expõe ajuste público de duração ou easing.

## Em desenvolvimento — Indicador discreto da busca automática

- Transformado o aviso de busca em uma pequena pílula flutuante, com indicador circular e animação suave.
- Retirado o aviso do fluxo vertical da tela: ele aparece sobre a biblioteca e não desloca nem reposiciona os livros.
- Mantida a varredura automática e a atualização da biblioteca ao concluir.

## Em desenvolvimento — Biblioteca sem importação manual

- Removido o botão flutuante de adicionar/importar livros e a ação duplicada no menu.
- A tela vazia agora explica que o Velmora localiza os livros automaticamente no armazenamento.

## Em desenvolvimento — Refinamento das configurações, licenças e conquistas

- Simplificada a área de aparência: removida a escolha entre capas e lombadas da tela de configurações; incluída uma entrada de Temas como espaço reservado para personalização futura.
- Reorganizada a tela de configurações com hierarquia mais clara, cartões consistentes e grupos de preferências mais fáceis de localizar.
- Redesenhada a tela Sobre: créditos, licença própria e licenças de terceiros aparecem em seções separadas.
- Melhorada a leitura dos textos integrais das licenças, com diálogo dimensionado, tipografia confortável e rolagem.
- Reorganizada a tela de estatísticas e conquistas, com resumo do progresso e indicadores mais claros.
- Corrigido o texto da conquista inicial de leitura.

## Em desenvolvimento — Ícones vetoriais da navegação inferior

- Substituídos os símbolos que eram renderizados como emojis por ícones vetoriais monocromáticos de biblioteca, estatísticas e ajustes.
- Aplicada a cor dinâmica do tema aos ícones, mantendo o destaque da seção selecionada.
- Mantidos o tamanho compacto e a navegação existente, sem adicionar dependências externas.

## Em desenvolvimento — Licença proprietária do Velmora

- Definida a licença própria do projeto como proprietária, com todos os direitos reservados a Breno2840.
- Adicionado o arquivo `LICENSE` na raiz do repositório e o texto correspondente aos recursos do aplicativo.
- A tela Sobre agora apresenta a licença do Velmora separadamente das licenças das bibliotecas de terceiros.
- As dependências continuam regidas por suas respectivas licenças.

## Em desenvolvimento — Ajustes do leitor EPUB

- Barra inferior agora acompanha a posição real do Readium no EPUB, com indicador de página/total e porcentagem; o percentual é arredondado e chega a 100% no fim da leitura.

- Aumentado de 3,5 para 8 segundos o tempo de exibição automática das pílulas de controles, dando mais tempo para ajustar a leitura.

- Barras superior e inferior redesenhadas como pílulas flutuantes com cantos amplamente arredondados e fundo translúcido.
- Pílula superior simplificada: seta de voltar, nome do livro e marcador de favorito, sem linha de capítulo.
- Área de leitura e controles respeitam os recortes físicos da tela (notch/câmera), mantendo o modo imersivo.

- Ativado o modo imersivo para ocultar as barras do sistema durante a leitura, restaurando-o quando a janela recupera o foco.
- Área de leitura agora ocupa a tela inteira; barra superior e controles inferiores ficam sobrepostos sem redimensionar a página.
- Barra inferior transformada em uma pílula flutuante compacta, centralizada e adaptada ao tema claro/escuro/sépia.

## Em desenvolvimento — Migração do leitor EPUB para Readium

- Substituído o paginador manual em WebView/CSS pelo Readium Kotlin Toolkit 3.2.0, seguindo a arquitetura usada pelo Liseur.
- O EPUB passa a usar paginação nativa do Readium, uma coluna por página, sem rolagem vertical e com transições animadas; o limite artificial de largura de texto foi removido.
- Mantidos os controles próprios do Velmora, os temas claro/escuro/sépia, tamanho da fonte, entrelinha, sumário, marcadores e retomada da leitura.
- O progresso agora é salvo como Locator do Readium, preservando a posição dentro do capítulo, não apenas o índice do capítulo.
- A importação preserva o arquivo EPUB original para abrir diretamente no Readium; livros importados por versões anteriores recebem um arquivo EPUB reconstruído sem alterar os arquivos originais do usuário.
- O motor CBR/OpenGL e a biblioteca não foram alterados.
- **Validação pendente:** ainda é necessário concluir a compilação Android e testar a abertura, a paginação e a retomada em aparelho real.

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

## 01/01/2027 — Marcador físico no leitor EPUB
- Adicionada fita visual na borda da página, com animação suave ao marcar e desmarcar capítulos.
- Incluída escolha entre cor automática (tema atual) e cinco cores fixas: vermelho, laranja, dourado, verde e azul.
- A preferência de cor é compartilhada entre publicações e os marcadores existentes são preservados.

## 01/01/2027 — Contraste dos controles do leitor EPUB
- Ajustada a cor dos controles de fonte (Aa) e tema (sol) para acompanhar o texto do tema ativo, mantendo contraste nos temas claro, sépia e escuro.

## 01/01/2027 — Estabilidade visual das capas na biblioteca
- Adicionado cache em memória para capas já decodificadas, evitando que desapareçam e sejam extraídas novamente ao retornar à tela inicial.
- A atualização do progresso continua funcionando sem exigir alterações no leitor EPUB/CBR.
