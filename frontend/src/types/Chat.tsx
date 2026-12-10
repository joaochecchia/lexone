export interface Chat {
  id: number;
  clienteId: number;
  escritorioId: number;
  dataCriacao?: string;
  status?: "open" | "closed";
  iaAtiva: boolean;
}
