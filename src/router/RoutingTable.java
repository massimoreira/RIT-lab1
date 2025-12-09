/**
 * Redes Integradas de Telecomunicacoes 
 * MEEC/MIEEC/MERSIM 2025/2026
 *
 * RoutingTable.java
 *
 * Objects that store routing table information and provide supporting functions
 *
 * @author Luis Bernardo
 */
package router;

import java.util.Collection;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Iterator;


/**
 * Store routing table information and provide supporting functions
 */
public final class RoutingTable {
    /** Routing table object */
    private final ConcurrentHashMap<Character,RouteEntry> rtab;
    
    /**
     * Constructor
     */
    public RoutingTable() {
        rtab= new ConcurrentHashMap<>();
    }

    /**
     * Constructor that clones table received
     * @param src  Initial table 
     */
    public RoutingTable(RoutingTable src) {
        rtab= new ConcurrentHashMap<>();
        merge_table(src, ' ', ' ');
    }
    
    /**
     * Check if the routing table is defined 
     * @return true if it is defined
     */
    public boolean is_valid() {
        return (rtab!=null) && !rtab.isEmpty();
    }
    
    /**
     * Clear the contents of the routing table
     */
    public void clear() {
        if (rtab!=null)
            rtab.clear();
    }
    
    /**
     * Add route entry to routing table
     * @param re RouteEntry object
     */
    public void add_route(RouteEntry re) {
        rtab.put(re.dest, re);
    }
    
    /**
     * Merge routing table - select the shortest distance and exclude routes through exclude_area
     * @param rt  Routing table to merge
     * @param exclude_area  Exclude area, ' ' does not exclude any area
     * @param exclude_dest  Exclude destination, ' ' does not exclude any destination
     */
    public void merge_table(RoutingTable rt, char exclude_area, char exclude_dest) {
        if ((rt == null) || !rt.is_valid())
            return;
        for (RouteEntry re: rt.rtab.values()) {
            if (re.dest == exclude_dest)
                continue;
            RouteEntry aux= rtab.get(re.dest);
            if ((re.next_hop_area != exclude_area) && 
                    ((aux==null) || (re.dist < aux.dist)))
                rtab.put(re.dest, new RouteEntry(re));
        }
    }
    
    /**
     * Returns the RouteEntry associated to a destination
     * @param dest destination
     * @return RouteEntry object
     */
    public RouteEntry get_RouteEntry(char dest) {
        if (!is_valid())
            return null;
        return rtab.get(dest);
    }
    
    /**
     * Return the route's set
     * @return set of all RouteEntry 
     */
    public Collection<RouteEntry> get_routeset() {
        if (!is_valid())
            return null;
        return rtab.values();
    }
    
    /**
     * Return the routing table as an array of Entry
     * @param exclude   address to be excluded from the vector
     * @return Entry vector with table contents 
     */
    public Entry[] get_Entry_vector(char exclude) {
        if (!is_valid())
            return null;
        int len= rtab.size();
        if (rtab.containsKey(exclude))
            len--;
        Entry[] vec= new Entry[len];
        Iterator<RouteEntry> it= rtab.values().iterator();
        for (int i= 0; (i<vec.length) && it.hasNext(); i++) {
            RouteEntry re= it.next();
            if (re.dest != exclude)
                vec[i]= new Entry(re);
            else
                i--;
        }
        return vec;
    }   
    
    /**
     * Returns the next hop address in the path to dest
     * @param dest destination
     * @return the next hop address
     */
    public char nextHop(char dest) {
        if (!is_valid())
            return ' ';
        RouteEntry re= get_RouteEntry(dest);
        if (re == null)
            return ' ';
        return re.next_hop;
    }
    
    /**
     * Builds an iterator to the RouteEntry values
     * @return 
     */
    public Iterator<RouteEntry> iterator() {
        if (!is_valid())
            return null;
        return rtab.values().iterator();
    }
    
    /**
     * Compare the local routing tables with rt
     * @param rt - routing table
     * @return true if rt is equal to rtab and not null, false otherwise
     */
    public boolean equal_RoutingTable(RoutingTable rt) {
        if ((rt == null) || !rt.is_valid() || is_valid() )
            return false;
        ConcurrentHashMap<Character, RouteEntry> map= rt.rtab;
        if (rtab.size() != map.size()) {
            return false;
        }
        Iterator<RouteEntry> it= rt.iterator();
        while (it.hasNext()) {
            RouteEntry re= it.next();
            if (!re.equals_to(rtab.get(re.dest))) {
                return false;
            }                
        }      
        return true;
    } 
    
    /**
     * Log the content of a routing table object
     * @param log Logging object
     */
    public void Log_routing_table(Log log) {
        if (rtab==null) {
            return;
        }
        for (RouteEntry re: rtab.values()) {
            log.Log(re.toString()+"\n");
        }
    }
    
}
