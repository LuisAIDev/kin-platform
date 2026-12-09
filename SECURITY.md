# Política de Seguridad — KIN Medical

KIN Medical maneja datos de salud, que son datos sensibles. La divulgación responsable
de vulnerabilidades es fundamental para proteger a pacientes, profesionales y clínicas.

---

## 1. Cómo reportar una vulnerabilidad

**No abra un issue público** para reportar un problema de seguridad.

Use uno de estos canales privados:

- **GitHub Security Advisories** (recomendado): pestaña *Security* → *Report a
  vulnerability* en el repositorio.
- **Correo privado:** [lguerragonzalez42@gmail.com](mailto:lguerragonzalez42@gmail.com)
- **GitHub:** [https://github.com/LuisAIDev](https://github.com/LuisAIDev)
- **LinkedIn:** [https://www.linkedin.com/in/luis-orlando-guerra-gonzalez-49aa30244](https://www.linkedin.com/in/luis-orlando-guerra-gonzalez-49aa30244)

Incluya, si es posible:

- descripción del problema y su impacto;
- pasos para reproducirlo (PoC), versión/commit afectado y entorno;
- cualquier mitigación que haya identificado;
- cómo desea ser acreditado (o si prefiere permanecer anónimo).

---

## 2. Plazos de respuesta (objetivo)

| Etapa | Plazo objetivo |
|---|---|
| Acuse de recibo | 3 días hábiles |
| Evaluación inicial y clasificación | 10 días hábiles |
| Actualización de estado | cada 15 días mientras siga abierto |
| Corrección o mitigación | según severidad; se coordina con el reportante |

Estos plazos son objetivos de buena fe y pueden variar según la complejidad.

---

## 3. Alcance

Se consideran dentro del alcance, entre otros:

- autenticación, autorización y control de acceso;
- exposición o fuga de datos de pacientes o profesionales;
- inyección (SQL, comandos, plantillas), SSRF, XSS, CSRF;
- fallos en la validación de permisos entre organizaciones/tenants;
- manejo inseguro de secretos, sesiones o tokens (JWT);
- vulnerabilidades en dependencias que afecten al producto desplegado.

Quedan **fuera de alcance**, salvo que demuestren impacto real:

- resultados de escáneres automáticos sin explotación demostrada;
- ingeniería social y ataques físicos;
- denegación de servicio por volumen sin una debilidad subyacente;
- problemas en servicios de terceros (Repórtelos a su proveedor);
- entornos de demostración con datos ficticios, salvo impacto en producción.

---

## 4. Divulgación coordinada y *safe harbor*

- Solicitamos **divulgación coordinada**: le pedimos no publicar detalles hasta que
  exista una corrección o hayan transcurrido **90 días** desde el reporte, lo que ocurra
  primero, salvo acuerdo distinto.
- Si actúa de **buena fe** y respeta esta política, no iniciaremos acciones legales por
  su investigación. No debe acceder, modificar ni exfiltrar datos de pacientes reales;
  use datos de prueba y el mínimo acceso necesario.

---

## 5. Versiones soportadas

Se da soporte de seguridad a la **última versión publicada** y a la rama principal. Las
versiones anteriores pueden no recibir correcciones; se recomienda actualizar.

---

## 6. Reconocimiento

Salvo que prefiera el anonimato, acreditaremos públicamente a quien reporte
responsablemente, con su consentimiento.

---

*Esta política no crea obligaciones contractuales más allá de lo aquí indicado y debe
revisarse periódicamente.*
