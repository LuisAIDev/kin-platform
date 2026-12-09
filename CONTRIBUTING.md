# Contribuir a KIN Medical

Gracias por querer contribuir. KIN Medical es un proyecto de salud con **licenciamiento
dual** (AGPL-3.0 + comercial). Para mantener ese modelo, toda contribución externa pasa
por un proceso sencillo de procedencia y licencia.

---

## 1. Antes de contribuir: CLA + DCO

Toda contribución requiere **dos cosas**:

1. **CLA firmado.** Lea y acepte [`CLA.md`](CLA.md). En él usted **conserva su
   copyright**, pero autoriza al Mantenedor a licenciar su aporte bajo AGPL-3.0 **y**
   bajo la licencia comercial. Sin CLA no podemos aceptar contribuciones.
2. **DCO (*Developer Certificate of Origin*).** Cada commit debe incluir la línea:

   ```
   Signed-off-by: Nombre Apellido <correo@ejemplo.com>
   ```

   Puede añadirla automáticamente con:

   ```
   git commit -s -m "Descripción del cambio"
   ```

El DCO certifica que usted tiene derecho a enviar el código; el CLA habilita el
relicenciamiento comercial. Ambos son complementarios.

Si contribuye en nombre de una empresa, confirme que está autorizado a aceptar el CLA.

---

## 2. Flujo de contribución

1. Abra un **issue** describiendo el problema o la propuesta antes de cambios grandes.
2. Haga un **fork** y cree una rama descriptiva (por ejemplo, `feat/…`, `fix/…`).
3. Escriba cambios **atómicos** y con **tests** cuando aplique.
4. Asegúrese de que el build y los tests pasan (ver el README de cada módulo).
5. Abra un **pull request** contra la rama principal, explicando el qué y el porqué.
6. Firme el CLA cuando el proceso lo solicite y confirme que cada commit lleva
   `Signed-off-by`.

---

## 3. Estándares del proyecto

- Siga las convenciones y el estilo del código existente.
- No incluya código de terceros sin declarar su licencia y verificar compatibilidad
  con AGPL-3.0 y con la vía comercial.
- No incluya secretos, credenciales ni datos de pacientes reales en el código, tests,
  issues o capturas.
- Documente decisiones relevantes (por ejemplo, con un ADR en `kin-docs/adr`).
- Respeten los principios de la Constitución KIN (`docs/CONSTITUCION_KIN.md`).

---

## 4. Conducta

Se espera un trato respetuoso y profesional en issues, pull requests y discusiones.
No se toleran el acoso, la discriminación ni la divulgación de datos sensibles de
terceros.

---

## 5. Seguridad

**No** reporte vulnerabilidades en issues públicos. Siga el procedimiento de
[`SECURITY.md`](SECURITY.md).

---

## 6. Licencia de las contribuciones

Al aceptar el CLA, usted acepta que su contribución pueda distribuirse bajo **AGPL-3.0**
y bajo la **licencia comercial** de KIN Medical. Usted conserva la titularidad de sus
derechos de autor.

Gracias por ayudar a construir infraestructura de salud abierta y sostenible.
