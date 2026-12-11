/**
 * Bounded context de interoperabilidad clínica (FHIR R4 / RDA).
 *
 * <p>Actúa como capa anticorrupción: consume un {@code ClinicalRecordSnapshot}
 * agnóstico del estándar y lo traduce a recursos FHIR mediante mappers puros y
 * deterministas. Los perfiles de país (p. ej. RDA Colombia) y los conectores de
 * transporte (IHCE) se enchufan sin acoplar el núcleo clínico.</p>
 */
package com.kinplatform.kin.interop;
