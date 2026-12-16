# Automatització amb GitHub Actions

Als dos documents de Maven hem aconseguit que el projecte `exercici-maven` es construeixi i es verifiqui amb **una sola comanda**:

```
mvnw verify
```

Però algú l'ha d'executar. En aquest document farem que ho faci **GitHub**, automàticament, cada vegada que passi alguna cosa al repositori: un *push*, un *tag* nou, o simplement que arribi dilluns.

Treballarem quatre casos d'ús sobre el projecte:

1. **Build automàtic** a cada *push* i a cada *pull request*.
2. **Publicació del jar** com a *release* quan es crea un *tag* de versió.
3. **Tasques programades**: una revisió setmanal del projecte.
4. **Notificacions per Telegram** amb el resultat.

Les comandes marcades amb ▶ són les que heu d'executar. Al final de cada cas hi ha una **tasca** que heu d'aplicar al vostre projecte.

---

## Índex

1. [Integració contínua i GitHub Actions](#1-integració-contínua-i-github-actions)
2. [Preparar el repositori](#2-preparar-el-repositori)
3. [Cas 1: build automàtic](#3-cas-1-build-automàtic)
4. [Cas 2: publicar el jar en fer un tag](#4-cas-2-publicar-el-jar-en-fer-un-tag)
5. [Cas 3: tasques programades](#5-cas-3-tasques-programades)
6. [Cas 4: notificacions per Telegram](#6-cas-4-notificacions-per-telegram)
7. [Bones pràctiques](#7-bones-pràctiques)
8. [Resum](#8-resum)

---

## 1. Integració contínua i GitHub Actions

### 1.1 La idea

La **integració contínua** (*Continuous Integration*, CI) consisteix a construir i provar el projecte **automàticament cada vegada que algú hi puja canvis**. Així els errors es detecten de seguida, quan encara és fàcil saber quin canvi els ha provocat, i no el dia abans de l'entrega.

Si a més el procés **publica** el resultat (un jar, una aplicació desplegada...), es parla de **lliurament continu** (*Continuous Delivery*, CD). Sovint es parla de les dues coses juntes com a **CI/CD**.

**GitHub Actions** és el sistema de CI/CD integrat a GitHub. Hi ha altres eines semblants (GitLab CI, Jenkins, Azure Pipelines...), però tenen els mateixos conceptes.

### 1.2 La divisió de feines amb Maven

És important entendre què fa cadascú:

- **Maven** sap **com** es construeix i es verifica el projecte. Funciona igual al vostre ordinador que al servidor.
- **GitHub Actions** decideix **quan** es construeix, **on** (en quina màquina) i **què es fa amb el resultat**.

Per això el treball dels documents anteriors era imprescindible: GitHub Actions només executarà les mateixes comandes `mvnw` que ja feu servir. Si `mvnw verify` funciona al vostre ordinador, funcionarà a GitHub.

### 1.3 Conceptes

```
 Esdeveniment                        Workflow  (.github/workflows/build.yml)
 (push, tag, horari...)  ──────►    ┌──────────────────────────────────────┐
                                    │ Job "build"     (runner: ubuntu)     │
                                    │  ├─ Step: descarrega el codi         │
                                    │  ├─ Step: instal·la el JDK           │
                                    │  ├─ Step: ./mvnw -B verify           │
                                    │  └─ Step: desa el jar                │
                                    └──────────────────────────────────────┘
```

| Concepte | Què és |
|---|---|
| **Workflow** | Un procés automatitzat. Es defineix en un fitxer YAML dins de la carpeta `.github/workflows/` del repositori. Un repositori pot tenir-ne diversos. |
| **Esdeveniment** (*event*, `on:`) | El que fa que s'executi el workflow: un *push*, un *pull request*, un *tag*, un horari, un clic manual... |
| **Job** | Un conjunt de passos que s'executen a la mateixa màquina. Un workflow pot tenir diversos jobs, que per defecte s'executen en paral·lel. |
| **Step** (pas) | Una acció concreta dins d'un job: o bé una comanda (`run:`), o bé una *action* (`uses:`). S'executen en ordre; si un falla, el job s'atura. |
| **Runner** | La màquina que executa el job. GitHub en proporciona de gratuïtes (Linux, Windows, macOS), que es creen noves per a cada execució i s'esborren en acabar. |
| **Action** | Un pas reutilitzable fet per algú altre, com una llibreria. Per exemple, `actions/checkout` descarrega el codi del repositori. N'hi ha milers al [GitHub Marketplace](https://github.com/marketplace?type=actions). |
| **Secret** | Un valor confidencial (una contrasenya, un *token*) guardat a la configuració del repositori, que els workflows poden fer servir sense que aparegui al codi. |
| **Artifact** | Un fitxer generat pel workflow (per exemple, el jar) que es desa perquè el pugueu baixar. |

> **Sobre YAML.** Els workflows s'escriuen en YAML, un format de text on **la indentació té significat** (com a Python). Feu servir sempre espais, mai tabuladors. La majoria d'errors en un workflow nou són errors d'indentació.

---

## 2. Preparar el repositori

### 2.1 Crear el repositori a GitHub

1. Entreu a GitHub i creeu un repositori nou: **New repository**.
2. Poseu-li de nom `exercici-maven`.
3. **No** marqueu cap opció d'afegir README, `.gitignore` ni llicència: el repositori ha de quedar buit, perquè hi pujarem el que ja tenim.

### 2.2 Permís d'execució de `mvnw`

Els runners que farem servir són **Linux**, i a Linux un script només es pot executar si té el **permís d'execució**. Windows no té aquest concepte, i per això, si heu creat `mvnw` a Windows, Git l'ha guardat sense el permís. Al runner fallaria així:

```
./mvnw: Permission denied
Error: Process completed with exit code 126.
```

Ho arreglem una sola vegada, indicant a Git que el fitxer és executable. Des de la carpeta `exercici-maven`:

▶
```
git update-index --chmod=+x mvnw
git commit -m "mvnw executable"
```

### 2.3 Pujar el projecte

GitHub us mostrarà les comandes per connectar el repositori local amb el remot. Seran semblants a aquestes (amb el vostre usuari):

▶
```
git remote add origin https://github.com/<usuari>/exercici-maven.git
git push -u origin main
```

La primera vegada, Git for Windows obrirà el navegador perquè inicieu la sessió a GitHub.

Comproveu a la web de GitHub que hi ha el codi i que **no** hi ha cap carpeta `target`.

---

## 3. Cas 1: build automàtic

**Objectiu:** que a cada *push* a `main`, i a cada *pull request*, GitHub construeixi el projecte, passi els tests i el control de cobertura, i deixi el fat jar a punt per baixar.

### 3.1 El workflow

Creeu el fitxer `.github\workflows\build.yml` (la carpeta `.github` va a l'arrel del repositori, al costat del `pom.xml` pare):

```yaml
name: Build

on:
  push:
    branches: [main]
  pull_request:
  workflow_dispatch:

jobs:
  build:
    runs-on: ubuntu-latest

    steps:
      - name: Descarrega el codi
        uses: actions/checkout@v7

      - name: Instal·la el JDK 17
        uses: actions/setup-java@v6
        with:
          distribution: temurin
          java-version: '17'
          cache: maven

      - name: Compila, passa els tests i comprova la cobertura
        run: ./mvnw -B verify

      - name: Desa el fat jar
        uses: actions/upload-artifact@v7
        with:
          name: generador-pdf
          path: generador-pdf/target/*-all.jar

      - name: Desa els informes de cobertura
        if: always()
        uses: actions/upload-artifact@v7
        with:
          name: informes-jacoco
          path: '**/target/site/jacoco/'
```

Anem per parts:

**`on:`, quan s'executa.**
- `push: branches: [main]`: quan es puja algun commit a la branca `main`.
- `pull_request:`: quan s'obre o s'actualitza un *pull request*. És el cas més important en un equip: es comprova el codi **abans** d'integrar-lo a `main`.
- `workflow_dispatch:`: afegeix un botó **Run workflow** a la web, per executar-lo a mà quan vulgueu.

**`jobs:`, què s'executa.** Hi ha un sol job, `build`, que s'executa en una màquina `ubuntu-latest`. Recordeu que cada execució comença amb una màquina **nova i buida**: no hi ha el codi, ni Java, ni res. Els primers passos ho preparen tot.

**Els passos:**

1. **`actions/checkout@v7`** descarrega el codi del repositori al runner. Gairebé tots els workflows comencen així.
2. **`actions/setup-java@v6`** instal·la un JDK. Diem quina distribució (`temurin`, la d'[Adoptium](https://adoptium.net/)) i quina versió, la mateixa que fem servir a classe. Amb **`cache: maven`**, GitHub guarda el repositori `.m2` entre execucions, i així Maven no ha de tornar a baixar totes les dependències cada vegada.
3. **`./mvnw -B verify`** és la comanda de sempre. A Linux els scripts s'executen amb `./`, i fem servir el wrapper perquè el runner no té Maven instal·lat. L'opció **`-B`** (*batch mode*) fa que Maven no esperi cap resposta de l'usuari i no faci servir colors, cosa que deixa els registres més nets. Si aquest pas falla (no compila, falla un test o no arriba a la cobertura mínima), el workflow es marca com a fallit.
4. **`actions/upload-artifact@v7`** desa el fat jar perquè es pugui baixar des de la web.
5. El segon `upload-artifact` desa els informes de JaCoCo. Té **`if: always()`**: per defecte, quan un pas falla, els següents no s'executen, però aquest volem que s'executi sempre. Si la construcció falla per cobertura, és precisament quan més ens interessa veure l'informe.

> **Les versions de les actions** (`@v7`, `@v6`...) són importants: fixen quina versió de l'action es fa servir, igual que fixàvem les versions dels plugins de Maven. Les que surten aquí són les actuals en el moment d'escriure el document (novembre de 2026).

### 3.2 Executar-lo

▶
```
git add .github
git commit -m "Build automàtic amb GitHub Actions"
git push
```

Aneu a la pestanya **Actions** del repositori a GitHub. Hi veureu una execució del workflow **Build** en marxa (groc), que acabarà en verd (✔) o en vermell (✘).

- Feu clic a l'execució i al job `build` per veure el **registre** de cada pas. És la mateixa sortida que veieu a la consola quan executeu Maven.
- A la part inferior de la pàgina de l'execució hi ha els **artifacts**: `generador-pdf` (un zip amb el fat jar) i `informes-jacoco`. Baixeu el jar i executeu-lo al vostre ordinador.

Fixeu-vos en la primera línia que mostra el programa en executar-lo:

```
generador-pdf 1.0-SNAPSHOT (2026-11-13 15:44, commit 544c599)
```

El commit és el que ha construït GitHub, que podeu trobar a la llista de commits de la web. És la informació que vam incrustar amb el `git-commit-id-maven-plugin`.

### 3.3 Una insígnia al README

Podeu mostrar l'estat del build a la pàgina principal del repositori. Creeu un fitxer `README.md` a l'arrel amb:

```markdown
# exercici-maven

![Build](https://github.com/<usuari>/exercici-maven/actions/workflows/build.yml/badge.svg)
```

La imatge mostra **passing** o **failing** segons el resultat de l'última execució.

### ✏️ Tasca 1

1. Afegiu el workflow `build.yml` al vostre repositori i comproveu que s'executa i acaba en verd.
2. Baixeu l'artifact amb el jar i executeu-lo. Comproveu que el commit que mostra coincideix amb el de GitHub.
3. **Trenqueu un test** (per exemple, canvieu el text esperat a `FormatadorTextTest`), feu commit i push. Comproveu que el build falla, i trobeu al registre **quin** test ha fallat i per què. Arregleu-lo i torneu a pujar-lo.
4. Feu el mateix amb la cobertura: pugeu temporalment `cobertura.minima` a `0.90` al POM pare. Busqueu el missatge de JaCoCo al registre i baixeu l'artifact `informes-jacoco`.
5. Afegiu la insígnia al `README.md`.
6. *(Opcional)* Creeu una branca, feu-hi un canvi i obriu un *pull request*. Observeu que el build s'executa automàticament i que el resultat apareix a la pàgina del *pull request*.

---

## 4. Cas 2: publicar el jar en fer un tag

**Objectiu:** quan decidim que el projecte està llest per a una versió, n'hi ha prou amb crear un **tag** de Git (per exemple `v1.0.0`). GitHub construirà el jar amb aquesta versió i crearà una **Release** a la pàgina del repositori, amb el jar adjunt perquè qualsevol el pugui baixar.

### 4.1 Tags i versions

Un **tag** de Git és un nom que s'enganxa a un commit concret, i normalment es fa servir per marcar versions. Farem servir el format `v` + [versió semàntica](https://semver.org/lang/ca/): `v1.0.0`, `v1.1.0`, `v2.0.0`...

Al POM, la versió és `1.0-SNAPSHOT` (en desenvolupament). Volem que el jar publicat tingui la versió del tag (`1.0.0`), sense `-SNAPSHOT`. Ho farem així: **el workflow llegirà la versió del nom del tag i la posarà als POM abans de construir.** Per a això farem servir el `versions-maven-plugin`, que modifica les versions de tots els POM d'un projecte multimòdul d'una sola vegada.

Afegiu-lo al **`pluginManagement`** del POM pare, per fixar-ne la versió:

```xml
        <plugin>
          <groupId>org.codehaus.mojo</groupId>
          <artifactId>versions-maven-plugin</artifactId>
          <version>2.25.1</version>
        </plugin>
```

Aquí sí que el posem a `pluginManagement` i no a `plugins`, perquè no el volem enganxar a cap fase: només l'invocarem directament des de la línia de comandes (`versions:set`), i el `pluginManagement` en fixa la versió. És l'altra cara del que vam veure al primer document.

Feu-ne commit i proveu-ho al vostre ordinador:

▶
```
git commit -am "Afegeix versions-maven-plugin"
mvnw versions:set "-DnewVersion=1.0.0" "-DgenerateBackupPoms=false"
```

Els tres POM (pare i fills) ara diuen `1.0.0`. **Desfeu el canvi** abans de continuar, perquè al repositori volem mantenir `1.0-SNAPSHOT`. Compte: aquesta comanda desfà **tots** els canvis que no estiguin en un commit (per això abans hem fet el commit del plugin):

▶
```
git checkout -- .
```

### 4.2 El workflow

Creeu `.github\workflows\release.yml`:

```yaml
name: Release

on:
  push:
    tags: ['v*']

permissions:
  contents: write

jobs:
  release:
    runs-on: ubuntu-latest

    steps:
      - uses: actions/checkout@v7

      - uses: actions/setup-java@v6
        with:
          distribution: temurin
          java-version: '17'
          cache: maven

      - name: Calcula la versió a partir del tag (v1.2.0 -> 1.2.0)
        run: echo "VERSIO=${GITHUB_REF_NAME#v}" >> "$GITHUB_ENV"

      - name: Posa la versió als POM
        run: ./mvnw -B versions:set "-DnewVersion=${VERSIO}" "-DgenerateBackupPoms=false"

      - name: Construeix
        run: ./mvnw -B verify

      - name: Crea la release a GitHub i hi adjunta el jar
        env:
          GH_TOKEN: ${{ github.token }}
        run: |
          gh release create "$GITHUB_REF_NAME" \
            "generador-pdf/target/generador-pdf-${VERSIO}-all.jar" \
            --title "generador-pdf ${VERSIO}" \
            --generate-notes
```

Novetats respecte al cas 1:

- **`on: push: tags: ['v*']`**: s'executa quan es puja un tag que comença per `v`. No s'executa amb els push normals.
- **`permissions: contents: write`**: per defecte, un workflow només pot **llegir** el repositori. Per crear una release cal permís d'escriptura, i l'hem de demanar explícitament. És el principi de **mínim privilegi**: cada workflow té només els permisos que necessita.
- **Variables d'entorn de GitHub.** Cada execució té un conjunt de variables predefinides. `GITHUB_REF_NAME` és el nom del tag (`v1.2.0`). L'expressió de bash `${GITHUB_REF_NAME#v}` hi treu la `v` del principi (`1.2.0`).
- **`>> "$GITHUB_ENV"`**: les variables d'un pas no existeixen als passos següents, perquè cada pas és un procés nou. Escrivint `NOM=valor` al fitxer especial `$GITHUB_ENV`, la variable queda disponible per a **tots els passos següents**.
- **`gh`** és la línia de comandes oficial de GitHub, que ja està instal·lada als runners. `gh release create` crea la release, hi adjunta el jar i, amb `--generate-notes`, escriu automàticament la llista de canvis des de la versió anterior.
- **`GH_TOKEN: ${{ github.token }}`**: `gh` necessita autenticar-se. GitHub crea automàticament un *token* temporal per a cada execució, amb els permisos indicats a `permissions`. La sintaxi `${{ ... }}` és una **expressió** de GitHub Actions, que GitHub substitueix abans d'executar el pas.

> **Per què no fem commit de la versió?** El workflow canvia la versió dels POM **només al runner**; al repositori continua sent `1.0-SNAPSHOT`. Així la font de veritat de la versió és el **tag**. És un enfocament senzill i habitual. L'alternativa clàssica (el `maven-release-plugin`) fa commits de canvi de versió al repositori abans i després del tag, i és més complexa de configurar.

### 4.3 Publicar una versió

Pugeu el workflow, i després creeu i pugeu el tag:

▶
```
git add .github
git commit -m "Publicació de releases"
git push

git tag v1.0.0
git push origin v1.0.0
```

Els tags **no** es pugen amb un `git push` normal: s'han de pujar explícitament.

A la pestanya **Actions** veureu una execució del workflow **Release**. Quan acabi, a la pàgina principal del repositori apareixerà **Releases → generador-pdf 1.0.0**, amb el fitxer `generador-pdf-1.0.0-all.jar` adjunt. Baixeu-lo i executeu-lo:

```
generador-pdf 1.0.0 (2026-11-13 16:02, commit 8d41e0a)
```

> Si el mateix tag es puja dues vegades, `gh release create` fallarà, perquè la release ja existeix. Una versió publicada no s'ha de modificar: si cal un canvi, es publica la versió següent.

### ✏️ Tasca 2

1. Afegiu el `versions-maven-plugin` al POM pare i el workflow `release.yml`.
2. Publiqueu la versió `v1.0.0` i comproveu que la release conté el jar i que el programa mostra la versió `1.0.0`.
3. Feu algun canvi al programa (per exemple, el text per defecte de `Main`), feu-ne commit i publiqueu la versió `v1.1.0`. Mireu les notes que ha generat automàticament GitHub.
4. Responeu: què passaria si féssiu un tag `v2.0.0` sobre un commit on algun test falla? Proveu-ho si no n'esteu segurs. Després esborreu el tag (`git push origin --delete v2.0.0` i `git tag -d v2.0.0`).

---

## 5. Cas 3: tasques programades

**Objectiu:** executar un workflow **periòdicament**, encara que ningú no faci cap canvi. Farem una **revisió setmanal**: cada dilluns, GitHub construirà el projecte des de zero i buscarà si hi ha versions noves de les dependències.

Per què construir un projecte que no ha canviat? Perquè **el món sí que canvia**: es publiquen versions noves de les llibreries (sovint amb correccions de seguretat), el JDK s'actualitza... Una revisió periòdica detecta aquests canvis abans que siguin un problema.

### 5.1 La sintaxi `cron`

Els horaris s'indiquen amb una expressió **cron**, un format clàssic dels sistemes Unix amb cinc camps:

```
┌───────────── minut (0-59)
│ ┌─────────── hora (0-23)
│ │ ┌───────── dia del mes (1-31)
│ │ │ ┌─────── mes (1-12)
│ │ │ │ ┌───── dia de la setmana (0-6, 0 = diumenge)
│ │ │ │ │
17 6 * * 1     → cada dilluns a les 6:17
0 */6 * * *    → cada 6 hores, en punt
30 22 * * 1-5  → de dilluns a divendres a les 22:30
```

L'asterisc vol dir "qualsevol". Podeu provar expressions a <https://crontab.guru/>.

> ⚠️ **Particularitats de GitHub:**
> - L'hora és sempre **UTC**. Les 6:17 UTC són les 7:17 a Barcelona a l'hivern i les 8:17 a l'estiu.
> - Les execucions programades poden **endarrerir-se** uns minuts, sobretot a les hores en punt, quan molts workflows es programen alhora. Per això és millor triar un minut "estrany" com el 17.
> - Només s'executen els workflows programats de la **branca per defecte** (`main`).
> - En repositoris **públics**, GitHub desactiva els workflows programats si el repositori passa **60 dies sense activitat**.

### 5.2 El workflow

Creeu `.github\workflows\setmanal.yml`:

```yaml
name: Revisió setmanal

on:
  schedule:
    # Cada dilluns a les 6:17 UTC (minut, hora, dia del mes, mes, dia de la setmana)
    - cron: '17 6 * * 1'
  workflow_dispatch:

jobs:
  revisio:
    runs-on: ubuntu-latest

    steps:
      - uses: actions/checkout@v7

      - uses: actions/setup-java@v6
        with:
          distribution: temurin
          java-version: '17'

      - name: Construeix des de zero (sense memòria cau)
        run: ./mvnw -B -U clean verify

      - name: Busca actualitzacions de dependències
        run: |
          ./mvnw -B -N versions:display-dependency-updates \
            "-DprocessDependencyManagementTransitive=false" \
            "-Dversions.outputFile=actualitzacions.txt"
          {
            echo "## Dependències amb versions noves"
            echo '```'
            cat actualitzacions.txt
            echo '```'
          } >> "$GITHUB_STEP_SUMMARY"
```

- **`schedule` + `cron`**: s'executa cada dilluns. **`workflow_dispatch`** és imprescindible per provar-lo: si no, hauríeu d'esperar fins dilluns!
- **Aquí no fem servir `cache: maven`**, i a Maven li passem **`-U`** (*update snapshots*), que l'obliga a comprovar-ho tot als repositoris remots. Volem una construcció "com si fos la primera vegada", per detectar per exemple que una dependència ja no es pot baixar.
- **`versions:display-dependency-updates`** és un altre goal del `versions-maven-plugin` que ja tenim: compara les versions del POM amb les que hi ha a Maven Central.
  - **`-N`** (*non-recursive*) l'executa només al POM pare, on tenim totes les versions centralitzades al `dependencyManagement`.
  - **`processDependencyManagementTransitive=false`** evita que llisti una per una les desenes de dependències que importa el BOM de JUnit. Només volem les que hem escrit nosaltres.
  - **`versions.outputFile`** desa el resultat en un fitxer, per poder-lo fer servir al pas següent.
- **`$GITHUB_STEP_SUMMARY`** és un altre fitxer especial: el que s'hi escrigui (en format Markdown) apareix com a **resum** a la pàgina de l'execució.
- **`run: |`**: el caràcter `|` permet escriure una comanda de diverses línies. La `\` al final d'una línia fa que la comanda continuï a la línia següent.

Proveu la comanda al vostre ordinador abans de pujar el workflow:

▶
```
mvnw -N versions:display-dependency-updates "-DprocessDependencyManagementTransitive=false"
```

```
[INFO] The following dependencies in Dependencies have newer versions:
[INFO]   org.junit.jupiter:junit-jupiter-api .................. 5.11.0 -> 6.1.3
[INFO]
[INFO] The following dependencies in Dependency Management have newer versions:
[INFO]   org.junit:junit-bom .................................. 5.11.0 -> 6.1.3
```

PDFBox i Commons Text no hi surten perquè ja són a l'última versió. El resultat que obtingueu vosaltres dependrà de les versions que es publiquin mentrestant.

### 5.3 Executar-lo

Pugeu el workflow. A **Actions → Revisió setmanal** veureu el botó **Run workflow**, per executar-lo sense esperar a dilluns. Quan acabi, a la pàgina de l'execució veureu el **resum** amb la llista de dependències.

### ✏️ Tasca 3

1. Afegiu el workflow `setmanal.yml` i executeu-lo a mà amb **Run workflow**. Comproveu el resum.
2. Canvieu temporalment l'horari perquè s'executi d'aquí a uns 10 minuts (recordeu: en **UTC**). Feu push i espereu que s'executi sol. Després torneu a posar l'horari setmanal.
3. Escriviu l'expressió cron per a "cada dia laborable a les 8:00 hora de Barcelona, a l'hivern".
4. Feu servir el resultat de la revisió: actualitzeu JUnit a la versió que proposa (al `junit-bom` del POM pare) i comproveu, a l'ordinador i a GitHub, que el projecte continua compilant i passant els tests.

---

## 6. Cas 4: notificacions per Telegram

**Objectiu:** rebre un missatge al mòbil amb el resultat dels workflows, sense haver d'entrar a GitHub.

Ho farem amb un **bot de Telegram**. Un bot és un compte de Telegram controlat per un programa, que pot enviar missatges a través d'una API web. Per enviar un missatge, n'hi ha prou amb una petició HTTP amb `curl`.

### 6.1 Crear el bot

1. A Telegram, obriu un xat amb **@BotFather** (el bot oficial per crear bots; comproveu que té la marca de verificació).
2. Envieu-li `/newbot` i seguiu les instruccions: un nom visible (per exemple, "Build exercici-maven") i un nom d'usuari que acabi en `bot` (per exemple, `exercici_maven_joan_bot`).
3. BotFather us respondrà amb un **token** semblant a `7123456789:AAH...`.

> ⚠️ **El token és una contrasenya.** Qui el tingui pot enviar missatges en nom del vostre bot. No l'escriviu mai en cap fitxer del repositori.

### 6.2 Obtenir l'identificador del xat

El bot necessita saber **a quin xat** ha d'enviar els missatges (el `chat_id`):

1. Busqueu el vostre bot a Telegram pel seu nom d'usuari, obriu-hi un xat i envieu-li qualsevol missatge (per exemple `/start`). Un bot no us pot escriure fins que vosaltres no li hàgiu escrit primer.
2. Obriu al navegador aquesta adreça, amb el vostre token:
   `https://api.telegram.org/bot<TOKEN>/getUpdates`
3. A la resposta (en format JSON), busqueu `"chat":{"id":123456789,...}`. Aquest número és el vostre `chat_id`.

> **Per a un grup** (per exemple, el de l'equip): afegiu el bot al grup, escriviu-hi una comanda adreçada al bot (`/start@nom_del_bot`) i torneu a consultar `getUpdates`. L'identificador d'un grup és un número **negatiu**.

Podeu comprovar que tot funciona enviant un missatge des del vostre ordinador (a PowerShell feu servir `curl.exe`, no `curl`):

```
curl.exe -X POST "https://api.telegram.org/bot<TOKEN>/sendMessage" -d chat_id=<CHAT_ID> -d text=Hola
```

### 6.3 Guardar-los com a secrets

A GitHub, al vostre repositori: **Settings → Secrets and variables → Actions → New repository secret**. Creeu-ne dos:

| Nom | Valor |
|---|---|
| `TELEGRAM_TOKEN` | El token del bot |
| `TELEGRAM_CHAT_ID` | L'identificador del xat |

Un cop desat, un secret **no es pot tornar a veure** des de la web, només substituir. Si per error un workflow l'escriu al registre, GitHub el substitueix per `***`.

### 6.4 Afegir la notificació al build

Afegiu aquest pas **al final** de `build.yml`:

```yaml
      - name: Avisa per Telegram
        if: always()
        env:
          TELEGRAM_TOKEN: ${{ secrets.TELEGRAM_TOKEN }}
          TELEGRAM_CHAT_ID: ${{ secrets.TELEGRAM_CHAT_ID }}
          ESTAT: ${{ job.status }}
          URL_EXECUCIO: ${{ github.server_url }}/${{ github.repository }}/actions/runs/${{ github.run_id }}
        run: |
          if [ "$ESTAT" = "success" ]; then ICONA="✅"; else ICONA="❌"; fi
          curl -sS -X POST "https://api.telegram.org/bot${TELEGRAM_TOKEN}/sendMessage" \
            -d chat_id="${TELEGRAM_CHAT_ID}" \
            --data-urlencode text="${ICONA} Build ${ESTAT} a ${GITHUB_REPOSITORY} (${GITHUB_REF_NAME})
          Commit: ${GITHUB_SHA::7} per ${GITHUB_ACTOR}
          ${URL_EXECUCIO}"
```

- **`if: always()`**: el pas s'executa tant si el build ha anat bé com si ha fallat. Volem saber-ho en tots dos casos.
- **`${{ secrets.NOM }}`** llegeix un secret. **`${{ job.status }}`** és l'estat del job fins aquest moment: `success`, `failure` o `cancelled`.
- **`env:`** passa aquests valors al pas com a **variables d'entorn**, i la comanda les fa servir com a `${NOM}`.
- **`--data-urlencode`** codifica el text perquè els espais, salts de línia i emojis arribin bé.
- **`${GITHUB_SHA::7}`** són els 7 primers caràcters del hash del commit (sintaxi de bash).

El missatge que rebreu serà semblant a:

```
✅ Build success a joan/exercici-maven (main)
Commit: 544c599 per joan
https://github.com/joan/exercici-maven/actions/runs/123456789
```

> **Seguretat: per què passem els valors per `env:`?** Podríem escriure `${{ secrets.TELEGRAM_TOKEN }}` directament dins de la comanda, i funcionaria. Però GitHub substitueix les expressions `${{ }}` **dins del text de la comanda** abans d'executar-la. Si el valor ve d'algú altre (el títol d'un *pull request*, el missatge d'un commit), podria contenir codi que s'acabaria executant al runner. Passant-ho tot per variables d'entorn, la comanda no canvia mai i aquest risc (anomenat *script injection*) desapareix. És un bon costum fer-ho sempre.

**Només en cas d'error.** Si rebre un missatge a cada push és massa, canvieu la condició per **`if: failure()`**: el pas només s'executarà si algun pas anterior ha fallat.

### 6.5 Afegir-la a la revisió setmanal

Per a la revisió setmanal és especialment útil, perquè ningú no està pendent de quan s'executa. Afegiu aquest pas al final de `setmanal.yml`, que envia també la llista d'actualitzacions:

```yaml
      - name: Envia el resultat per Telegram
        if: always()
        env:
          TELEGRAM_TOKEN: ${{ secrets.TELEGRAM_TOKEN }}
          TELEGRAM_CHAT_ID: ${{ secrets.TELEGRAM_CHAT_ID }}
          ESTAT: ${{ job.status }}
        run: |
          MISSATGE="Revisió setmanal de ${GITHUB_REPOSITORY}: ${ESTAT}"
          if [ -s actualitzacions.txt ]; then
            MISSATGE="${MISSATGE}
          $(cat actualitzacions.txt)"
          fi
          curl -sS -X POST "https://api.telegram.org/bot${TELEGRAM_TOKEN}/sendMessage" \
            -d chat_id="${TELEGRAM_CHAT_ID}" \
            --data-urlencode text="${MISSATGE}"
```

(`[ -s fitxer ]` és cert si el fitxer existeix i no és buit.)

### 6.6 I Slack?

Amb Slack la idea és la mateixa. En lloc d'un bot, es crea un ***Incoming Webhook*** (una URL secreta associada a un canal), es desa com a secret (per exemple `SLACK_WEBHOOK_URL`) i s'hi envia un JSON:

```yaml
      - name: Avisa per Slack
        if: failure()
        env:
          SLACK_WEBHOOK_URL: ${{ secrets.SLACK_WEBHOOK_URL }}
        run: |
          curl -sS -X POST -H 'Content-type: application/json' \
            --data "{\"text\":\"❌ Ha fallat el build de ${GITHUB_REPOSITORY}\"}" \
            "$SLACK_WEBHOOK_URL"
```

També hi ha actions ja fetes al Marketplace per a Telegram, Slack, Discord, Teams... Aquí hem fet servir `curl` directament perquè es vegi què passa realment: només és una petició HTTP.

### ✏️ Tasca 4

1. Creeu el bot, obteniu el `chat_id` i proveu d'enviar un missatge amb `curl` des del vostre ordinador.
2. Creeu els dos secrets al repositori i afegiu la notificació a `build.yml`. Feu un push i comproveu que rebeu el missatge.
3. Trenqueu un test i comproveu que rebeu el missatge d'error. Després canvieu la condició a `if: failure()` i comproveu que, quan tot va bé, ja no rebeu cap missatge.
4. Afegiu la notificació a `setmanal.yml` i executeu-lo a mà.
5. *(Opcional)* Afegiu una notificació al workflow `release.yml` que avisi quan es publica una versió nova, amb l'enllaç a la release (`${{ github.server_url }}/${{ github.repository }}/releases/tag/${GITHUB_REF_NAME}`).

---

## 7. Bones pràctiques

- **El workflow només crida Maven.** Tota la lògica de construcció ha d'estar al POM, de manera que `mvnw verify` doni el mateix resultat a l'ordinador i a GitHub. Si un workflow comença a tenir molts passos de construcció, és probable que aquella lògica hauria d'estar a Maven.
- **Mai secrets al codi.** Tokens, contrasenyes i URLs secretes van sempre a **Secrets**. Si per error en pugeu un al repositori, no n'hi ha prou amb esborrar-lo: queda a l'historial de Git. Cal **revocar-lo** i generar-ne un de nou (amb BotFather: `/revoke`).
- **Mínim privilegi.** Doneu a cada workflow només els permisos (`permissions:`) que necessita.
- **Fixeu les versions** de les actions (`@v7`), igual que les dels plugins de Maven.
- **Els *pull requests* de *forks* no tenen accés als secrets**, per seguretat. Si algú de fora proposa un canvi, el build s'executarà però la notificació de Telegram fallarà. Això és intencionat.
- **Els minuts són limitats.** En repositoris públics, els runners estàndard són gratuïts. En repositoris privats, cada compte té un nombre limitat de minuts al mes. La memòria cau de Maven (`cache: maven`) ajuda a reduir-los.
- **Proveu les comandes abans al vostre ordinador.** Cada intent a GitHub requereix un commit i esperar el runner. Una comanda que no funciona al vostre ordinador tampoc no funcionarà allà.

---

## 8. Resum

Al final tindreu aquesta estructura:

```
exercici-maven/
├── .github/
│   └── workflows/
│       ├── build.yml       ← cada push i pull request
│       ├── release.yml     ← cada tag v*
│       └── setmanal.yml    ← cada dilluns, i a mà
├── README.md               ← amb la insígnia del build
├── pom.xml
├── mvnw, mvnw.cmd
├── formatador-text/
└── generador-pdf/
```

| Cas | Esdeveniment (`on:`) | Què fa | Conceptes nous |
|---|---|---|---|
| Build automàtic | `push`, `pull_request`, `workflow_dispatch` | `mvnw verify` i desa el jar i els informes | workflow, job, step, runner, action, artifact, `if: always()` |
| Release | `push: tags: ['v*']` | Construeix amb la versió del tag i crea una release amb el jar | `permissions`, variables de GitHub, `$GITHUB_ENV`, `gh` |
| Revisió setmanal | `schedule` (cron), `workflow_dispatch` | Construcció des de zero i llista d'actualitzacions | cron en UTC, `$GITHUB_STEP_SUMMARY` |
| Notificacions | (pas afegit als altres) | Missatge de Telegram amb el resultat | secrets, `env:`, `job.status`, `if: failure()` |

| Expressió o variable | Valor |
|---|---|
| `${{ secrets.NOM }}` | Un secret del repositori |
| `${{ job.status }}` | `success`, `failure` o `cancelled` |
| `${{ github.token }}` | Token temporal de l'execució |
| `GITHUB_REPOSITORY` | `usuari/exercici-maven` |
| `GITHUB_REF_NAME` | Nom de la branca o del tag |
| `GITHUB_SHA` | Hash complet del commit |
| `GITHUB_ACTOR` | Usuari que ha provocat l'execució |
| `$GITHUB_ENV` | Fitxer per passar variables als passos següents |
| `$GITHUB_STEP_SUMMARY` | Fitxer amb el resum en Markdown de l'execució |

Documentació oficial: <https://docs.github.com/actions>.
