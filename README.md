# MoniMed

Aplicação Android *offline-first* de acompanhamento terapêutico, monitorização de tensão arterial, lembretes de medicação, deteção automática de quedas e alertas de emergência SOS.

- **Unidade Curricular:** Programação de Dispositivos Móveis — Universidade da Beira Interior (UBI)
- **Grupo 3:** Bruno Salvador (53588), Júlia Santos (53754), Letizia Coelli (53640)
- **Versão:** `v1.0` (`versionCode = 1`)
- **Relatório:** [`docs/MoniMed_Relatorio.pdf`](docs/MoniMed_Relatorio.pdf)

---

## 1. Perfis de Utilização

- **Cuidador (`CAREGIVER`):** Autenticação por *Phone OTP* (SMS), gestão multi-utente (criar, editar, remover e alternar utentes), planos de medicação, consultas, registos de tensão arterial, código de emparelhamento de 6 dígitos e receção de notificações prioritárias (`SOS`, `BP_CRISIS`, `MISSED_DOSE`).
- **Utente Dependente:** Associação sem conta por código de 6 dígitos (`link_patient`), interface simplificada de alto contraste em orientação vertical fixa, tomas do dia, tensão arterial, barra/botão SOS permanente com coordenadas GPS, deteção de quedas e saída protegida por PIN do cuidador.
- **Utente Autónomo (`AUTONOMOUS`):** Autenticação por *Phone OTP*, gestão autónoma da própria medicação, consultas, tensão arterial e contacto SOS de emergência.

---

## 2. Tecnologias, Dependências e Versões

Configuração declarada em [`gradle/libs.versions.toml`](gradle/libs.versions.toml) e [`app/build.gradle.kts`](app/build.gradle.kts):

| Componente | Versão |
| :--- | :--- |
| **Kotlin / AGP / Java** | Kotlin `2.5.0`, Android Gradle Plugin `9.5.3`, Java `25` |
| **Android SDK** | `compileSdk = 37.2`, `minSdk = 29`, `targetSdk = 37` |
| **UI** | Jetpack Compose BOM `2026.12.00`, Material 3, Navigation 3 `1.2.2` |
| **Persistência Local** | Room 3 (`3.0.3`) + `sqlite-bundled` (`2.7.1`) |
| **Sincronização & Backend** | PowerSync `1.16.3` (`integration-room`, `connector-supabase`), Supabase Kotlin SDK `3.9.0`, Ktor `3.6.2` |
| **Encriptação Local** | Jetpack DataStore `1.3.0` + Google Tink `1.24.0` |
| **Notificações Push** | Firebase BoM `35.3.0` (`firebase-messaging`, `firebase-installations`), Google Services `4.6.0` |
| **Testes** | JUnit `4.13.2`, `kotlinx-coroutines-test` `1.11.0`, AndroidX JUnit `1.3.0`, Compose UI Test |

---

## 3. Segurança e Chaves no Repositório (Importante)

**Este repositório não contém palavras-passe, chaves administrativas nem credenciais privadas.**

Os identificadores presentes em [`app/build.gradle.kts`](app/build.gradle.kts) e [`app/google-services.json`](app/google-services.json) **são públicos por conceção** em aplicações cliente Android:

- **`SUPABASE_URL` e `SUPABASE_PUBLISHABLE_KEY` (`sb_publishable_...`):** São a ligação pública e a chave *publishable* do projeto Supabase. Todo o acesso aos dados é imposto no servidor PostgreSQL através de **Row Level Security (RLS)** (`private.has_patient_access`), `rate limiting` na associação por PIN (`link_patient`, `verify_caregiver_pin`) e funções `SECURITY DEFINER` com `search_path` restrito.
- **`POWERSYNC_URL`:** Endereço público do serviço PowerSync; a sincronização exige um JWT autenticado válido do Supabase e apenas replica registos permitidos pelas *Sync Streams* (`supabase/sync-rules.yaml`).
- **`app/google-services.json`:** Contém apenas a configuração pública de cliente Firebase necessária para registar o dispositivo no Firebase Cloud Messaging (FCM) e receber alertas prioritários. Não expõe Firestore, Realtime Database nem credenciais administrativas.

**Segredos privados configurados separadamente (fora do Git):**
- `SUPABASE_SERVICE_ROLE_KEY`, `SOS_WEBHOOK_SECRET` e `FCM_SERVICE_ACCOUNT_JSON` (variáveis privadas da *Edge Function* `send-sos-push` no Supabase).
- Variáveis `.env` e credenciais JWT/DB do servidor PowerSync *self-hosted*.
- Ficheiros locais de máquina (`local.properties`, `.env`, *keystores*).

---

## 4. Instalação, Configuração e Execução

### Pré-requisitos
- Android Studio atualizado com **JDK 25** e **Android SDK 37.2** (`compileSdk 37.2`).
- Dispositivo físico ou emulador Android com **API >= 29**.

### Compilar e instalar a aplicação (Debug)
Na raiz do repositório:

```powershell
.\gradlew.bat assembleDebug
```

Para instalar diretamente num dispositivo/emulador ligado via ADB:

```powershell
.\gradlew.bat installDebug
```

### Configuração de Backend (caso pretenda replicar numa instância própria)
1. **Supabase PostgreSQL:** Executar [`supabase/schema.sql`](supabase/schema.sql) no editor SQL do projeto Supabase (tabelas, índices, RLS, *triggers*, publicação `powersync` e RPCs).
2. **Edge Function (`send-sos-push`):** Fazer *deploy* de [`supabase/functions/send-sos-push`](supabase/functions/send-sos-push) com `--no-verify-jwt` e definir os segredos privados `SOS_WEBHOOK_SECRET` e `FCM_SERVICE_ACCOUNT_JSON` no painel do Supabase.
3. **PowerSync:** Configurar a instância com [`supabase/sync-rules.yaml`](supabase/sync-rules.yaml) (`edition: 3` Sync Streams).
4. **Android Client:** Substituir `SUPABASE_URL`, `SUPABASE_PUBLISHABLE_KEY` e `POWERSYNC_URL` em [`app/build.gradle.kts`](app/build.gradle.kts) e colocar o ficheiro `app/google-services.json` do projeto Firebase correspondente.

---

## 5. Testes e Avaliação

### Testes Automatizados
Executar todos os testes unitários locais (sem necessidade de emulador):

```powershell
.\gradlew.bat testDebugUnitTest
```

Inclui:
- `FallDetectorTest`: validação da máquina de estados do acelerómetro (queda livre, impacto, imobilidade e *cooldown*).
- `MedicationReminderSchedulerTest`: agendamento de alarmes locais e escalamento `MISSED_DOSE`.
- `MoniMedAuthAndViewModelTest`: fluxos de autenticação, normalização de telefone, retry/descarte do PowerSync e resolução de perfil.
- `MoniMedMappingTest`: mapeamentos Room 3 <-> UI e classificação de tensão arterial (normas ESC/ESH).

Verificação de qualidade e compilação dos testes instrumentados:

```powershell
.\gradlew.bat lintDebug compileDebugAndroidTestKotlin
```

Para executar os testes instrumentados (`SyncSignOutInstrumentedTest`, `AppointmentFormAndDependentSignOutTest`) num dispositivo/emulador ligado:

```powershell
.\gradlew.bat connectedDebugAndroidTest
```

### Dados de Exemplo e Acesso de Avaliação
- Os ecrãs de pré-visualização utilizam dados de demonstração definidos em [`PreviewFixtures.kt`](app/src/main/java/pt/ubi/di/pdm/monimed/ui/model/PreviewFixtures.kt).
- Caso seja necessário testar uma conta ou código de emparelhamento específico durante a avaliação, as credenciais de teste são facultadas ao docente por canal reservado.
