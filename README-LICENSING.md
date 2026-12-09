# Gobernanza y Licenciamiento — KIN Medical

Este documento explica **cómo está licenciado** KIN Medical y **cómo se gobierna** la
propiedad intelectual y las contribuciones. No sustituye los textos legales: es una
guía de orientación. Para el detalle, consulte los archivos enlazados.

---

## 1. Modelo: licenciamiento dual

KIN Medical es de **código abierto con licenciamiento dual**. Usted elige una vía:

| Vía | Licencia | Para quién | Costo |
|---|---|---|---|
| **A** | AGPL-3.0 | Salud pública, hospitales, clínicas, gobiernos, academia, ONG y todo uso que cumpla la AGPL | **Gratis** |
| **B** | Comercial | Proveedores que venden, alojan (SaaS) o embeben KIN sin publicar sus cambios | **Contrato comercial** |

- **Vía A (AGPL-3.0):** incluye la obligación del §13 (ofrecer el código fuente a los
  usuarios si se ofrece como servicio en red).
- **Vía B (comercial):** alternativa contractual para quien no puede o no quiere cumplir
  la AGPL. No transfiere copyright ni marca.

> Un hospital o clínica que usa KIN **para sí mismo** no necesita licencia comercial:
> le basta cumplir la AGPL-3.0.

---

## 2. Archivos de licenciamiento

| Archivo | Qué contiene |
|---|---|
| [`LICENSE`](LICENSE) | Mapa del modelo dual y cómo elegir |
| [`LICENSE-AGPL`](LICENSE-AGPL) | Texto íntegro oficial de la AGPL-3.0 |
| [`COMMERCIAL-LICENSE.md`](COMMERCIAL-LICENSE.md) | Quién necesita licencia comercial y qué otorga |
| [`NOTICE`](NOTICE) | Atribución de componentes de terceros y sus licencias |
| [`TRADEMARK-POLICY.md`](TRADEMARK-POLICY.md) | Uso de la marca "KIN" y de los forks |
| [`CLA.md`](CLA.md) | Acuerdo de licencia de colaborador (relicenciamiento) |
| [`CONTRIBUTING.md`](CONTRIBUTING.md) | Cómo contribuir (CLA + DCO) |
| [`SECURITY.md`](SECURITY.md) | Divulgación responsable de vulnerabilidades |

> `LICENSE-PROPRIETARY.md` se conserva **solo como referencia histórica** y está
> **OBSOLETO**. No rige el uso actual del proyecto.

---

## 3. Gobierno de las contribuciones

Para que el modelo dual sea sostenible, el Titular debe poder licenciar **todas** las
contribuciones tanto bajo AGPL-3.0 como bajo la licencia comercial. Por eso:

1. Toda contribución externa requiere **CLA** (usted conserva su copyright y autoriza
   el relicenciamiento).
2. Todo commit requiere **DCO** (`Signed-off-by`) para acreditar procedencia.
3. Código de terceros solo se acepta si su licencia es compatible con ambas vías y se
   declara en `NOTICE`.

Titular actual del copyright: **Luis Orlando Guerra González** (persona natural). Una
futura fundación o sociedad podrá asumir la titularidad mediante cesión formal por
escrito, reflejada en [`CLA.md`](CLA.md) y en [`LICENSE`](LICENSE).

---

## 4. Relación con Digital Public Goods (DPG) y OHS-SF

El licenciamiento bajo AGPL-3.0 cumple el indicador DPG de **licencia aprobada por la
OSI**. Otros indicadores (FHIR, validación clínica, titularidad formal, exportación de
datos) se abordan por separado y **no** quedan resueltos por este licenciamiento. Ver el
plan del proyecto.

---

## 5. Preguntas frecuentes

**¿Puedo usar KIN en mi hospital gratis?**
Sí, bajo AGPL-3.0, cumpliendo sus obligaciones (incluido publicar cambios y, si aplica
el §13, ofrecer el código a los usuarios del servicio).

**¿Puedo vender un SaaS basado en KIN sin publicar mi código?**
No bajo AGPL-3.0. Necesita una licencia comercial (Vía B).

**¿Puedo hacer un fork y publicarlo?**
Sí, bajo AGPL-3.0, respetando la [`TRADEMARK-POLICY.md`](TRADEMARK-POLICY.md): cambie el
nombre y aclare que no es el proyecto oficial.

**¿Contribuir me quita mis derechos?**
No. Usted conserva su copyright; el CLA solo autoriza al Titular a relicenciar.

---

*Esta guía puede actualizarse. Prevalece siempre el texto de cada licencia/contrato.*
