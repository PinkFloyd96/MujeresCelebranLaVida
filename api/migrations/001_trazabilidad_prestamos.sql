-- Sprint 4: vinculación explícita de movimientos con préstamos.
-- Es idempotente: puede ejecutarse más de una vez.
ALTER TABLE public.movimiento ADD COLUMN IF NOT EXISTS id_prestamo integer;
DO $$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_movimiento_prestamo') THEN
    ALTER TABLE public.movimiento ADD CONSTRAINT fk_movimiento_prestamo
      FOREIGN KEY (id_prestamo) REFERENCES public.prestamo(id_prestamo);
  END IF;
END $$;
CREATE INDEX IF NOT EXISTS idx_movimiento_articulo_fecha ON public.movimiento(id_articulo, fecha_movimiento DESC);
CREATE INDEX IF NOT EXISTS idx_movimiento_prestamo ON public.movimiento(id_prestamo);
